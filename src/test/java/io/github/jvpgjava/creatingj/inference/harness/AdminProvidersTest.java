package io.github.jvpgjava.creatingj.inference.harness;

import io.github.jvpgjava.creatingj.bootstrap.config.provider.AiProviderProperties;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolFactory;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties;
import io.github.jvpgjava.creatingj.bootstrap.config.provider.ProviderPoolProperties.ProviderSettings;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.identity.application.port.in.ListUsersUseCase.UserSortField;
import io.github.jvpgjava.creatingj.identity.application.port.out.UserStorePort;
import io.github.jvpgjava.creatingj.identity.domain.AccountStatus;
import io.github.jvpgjava.creatingj.identity.domain.Email;
import io.github.jvpgjava.creatingj.identity.domain.Role;
import io.github.jvpgjava.creatingj.identity.domain.User;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.controller.v1.AdminProviderController;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.mapper.v1.ProviderHttpMapper;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.HarnessModelGatewayAdapter;
import io.github.jvpgjava.creatingj.inference.adapter.out.provider.ProviderEndpoint;
import io.github.jvpgjava.creatingj.inference.application.port.out.ModelGatewayPort;
import io.github.jvpgjava.creatingj.inference.application.usecase.ListConfiguredProvidersInteractor;
import io.github.jvpgjava.creatingj.inference.application.usecase.TestProviderInteractor;
import io.github.jvpgjava.creatingj.inference.domain.GenerationChunk;
import io.github.jvpgjava.creatingj.inference.domain.GenerationRequest;
import io.github.jvpgjava.creatingj.inference.domain.ModelCompletionResult;
import io.github.jvpgjava.creatingj.inference.domain.ModelProviderException;
import io.github.jvpgjava.creatingj.inference.domain.PrivacyClass;
import io.github.jvpgjava.creatingj.inference.domain.ProviderCircuitBreaker;
import io.github.jvpgjava.creatingj.inference.domain.ProviderFailureKind;
import io.github.jvpgjava.creatingj.inference.domain.ProviderId;
import io.github.jvpgjava.creatingj.inference.domain.ProviderModelDescriptor;
import io.github.jvpgjava.creatingj.inference.domain.ProviderTestResult;
import io.github.jvpgjava.creatingj.inference.domain.TokenUsage;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminProvidersTest {

    private static final Instant NOW = Instant.parse("2026-12-30T12:00:00Z");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static ProviderModelDescriptor model(ProviderId provider, String modelId, boolean vision) {
        return ProviderModelDescriptor.builder(provider, modelId)
                .vision(vision).privacy(PrivacyClass.NO_TRAINING).freeTier(true).build();
    }

    private static ModelGatewayPort client(
            AtomicInteger calls, AtomicReference<GenerationRequest> lastRequest,
            RuntimeException failure) {
        return new ModelGatewayPort() {
            @Override
            public ModelCompletionResult complete(GenerationRequest request) {
                calls.incrementAndGet();
                lastRequest.set(request);
                if (failure != null) {
                    throw failure;
                }
                return new ModelCompletionResult("ok", request.modelId(), "stop",
                        new TokenUsage(5, 1, 6));
            }

            @Override
            public ModelCompletionResult stream(GenerationRequest request,
                    Consumer<GenerationChunk> onChunk, BooleanSupplier cancelled) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<String> listAvailableModels() {
                return List.of();
            }
        };
    }

    private static HarnessModelGatewayAdapter harness(List<ProviderEndpoint> endpoints) {
        return new HarnessModelGatewayAdapter(endpoints, null,
                new ProviderCircuitBreaker(3, Duration.ofSeconds(60)), () -> NOW);
    }

    private static User user(Role role) {
        return User.active(UserId.newId(), Email.of("pessoa@creatingj.dev"), "Pessoa",
                "hash", Set.of(role), null, NOW);
    }

    private static UserStorePort userStore(User... users) {
        Map<UserId, User> byId = new java.util.HashMap<>();
        for (User user : users) {
            byId.put(user.id(), user);
        }
        return new UserStorePort() {
            @Override public User save(User user) { byId.put(user.id(), user); return user; }
            @Override public Optional<User> findById(UserId id) { return Optional.ofNullable(byId.get(id)); }
            @Override public Optional<User> findByEmail(Email email) { return Optional.empty(); }
            @Override public boolean existsByEmail(Email email) { return false; }
            @Override public List<User> findPage(int page, int size, AccountStatus status,
                    UserSortField sortBy, boolean ascending) { return List.of(); }
            @Override public long count(AccountStatus status) { return byId.size(); }
        };
    }

    // (1) teste isolado: so aquele provedor, modelo chat padrao, sem fallback
    @Test
    void testProviderCallsOnlyThatProviderOnItsDefaultChatModel() {
        var groqCalls = new AtomicInteger();
        var zaiCalls = new AtomicInteger();
        var zaiRequest = new AtomicReference<GenerationRequest>();
        var harness = harness(List.of(
                new ProviderEndpoint(ProviderId.GROQ,
                        client(groqCalls, new AtomicReference<>(), null),
                        List.of(model(ProviderId.GROQ, "llama-3.3-70b-versatile", false))),
                new ProviderEndpoint(ProviderId.ZAI,
                        client(zaiCalls, zaiRequest, null),
                        List.of(model(ProviderId.ZAI, "glm-4.6v-flash", true),
                                model(ProviderId.ZAI, "glm-4.7-flash", false),
                                model(ProviderId.ZAI, "glm-4.5-flash", false)))));

        ProviderTestResult result = harness.testProvider(ProviderId.ZAI);

        assertThat(result.provider()).isEqualTo(ProviderId.ZAI);
        assertThat(result.model()).isEqualTo("glm-4.7-flash");
        assertThat(result.status()).isEqualTo(ProviderTestResult.Status.OK);
        assertThat(result.errorKind()).isNull();
        assertThat(result.latencyMs()).isGreaterThanOrEqualTo(0L);
        assertThat(zaiCalls.get()).isEqualTo(1);
        assertThat(groqCalls.get()).isZero();
        assertThat(zaiRequest.get().modelId()).isEqualTo("glm-4.7-flash");
        assertThat(zaiRequest.get().maxTokens()).isLessThanOrEqualTo(256);
    }

    @Test
    void testProviderFailureIsTypedAndNeverLeaksProviderBodyOrKey() {
        var calls = new AtomicInteger();
        var harness = harness(List.of(new ProviderEndpoint(ProviderId.OPENROUTER,
                client(calls, new AtomicReference<>(), new ModelProviderException(
                        ProviderFailureKind.UNAUTHORIZED,
                        "401 corpo-do-provedor chave-secreta-123")),
                List.of(model(ProviderId.OPENROUTER, "openrouter/auto", false)))));

        ProviderTestResult result = harness.testProvider(ProviderId.OPENROUTER);

        assertThat(result.status()).isEqualTo(ProviderTestResult.Status.ERROR);
        assertThat(result.errorKind()).isEqualTo(ProviderFailureKind.UNAUTHORIZED);
        assertThat(result.toString())
                .doesNotContain("corpo-do-provedor", "chave-secreta-123");
    }

    @Test
    void testProviderAbsentOrWithoutChatModelIsNotFound() {
        var harness = harness(List.of(new ProviderEndpoint(ProviderId.KILO,
                client(new AtomicInteger(), new AtomicReference<>(), null), List.of())));

        assertThatThrownBy(() -> harness.testProvider(ProviderId.GROQ))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
        assertThatThrownBy(() -> harness.testProvider(ProviderId.KILO))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    // (1)+(2) somente ADMIN; slug desconhecido e 404
    @Test
    void adminUseCasesRejectNonAdminAndUnknownSlug() {
        User admin = user(Role.ADMIN);
        User member = user(Role.MEMBER);
        var harness = harness(List.of(new ProviderEndpoint(ProviderId.GROQ,
                client(new AtomicInteger(), new AtomicReference<>(), null),
                List.of(model(ProviderId.GROQ, "llama-3.3-70b-versatile", false)))));
        var store = userStore(admin, member);
        var list = new ListConfiguredProvidersInteractor(store, harness);
        var test = new TestProviderInteractor(store, harness);

        assertThat(list.execute(admin.id())).hasSize(1);
        assertThat(test.execute(admin.id(), "groq").status())
                .isEqualTo(ProviderTestResult.Status.OK);

        assertThatThrownBy(() -> list.execute(member.id()))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> test.execute(member.id(), "groq"))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.FORBIDDEN);
        assertThatThrownBy(() -> test.execute(admin.id(), "provedor-que-nao-existe"))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
        // Sem chave no pool (ausente) tambem e 404, mesmo sendo slug valido.
        assertThatThrownBy(() -> test.execute(admin.id(), "openrouter"))
                .isInstanceOf(DomainException.class)
                .extracting(ex -> ((DomainException) ex).errorCode())
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    // (2) listagem: provider/modelos/privacidade, sem segredo no DTO
    @Test
    void listProvidersResponseCarriesModelsAndPrivacyWithoutSecret() {
        User admin = user(Role.ADMIN);
        var harness = harness(List.of(new ProviderEndpoint(ProviderId.ZAI,
                client(new AtomicInteger(), new AtomicReference<>(), null),
                List.of(model(ProviderId.ZAI, "glm-4.7-flash", false),
                        model(ProviderId.ZAI, "glm-4.6v-flash", true)))));
        var store = userStore(admin);
        var controller = new AdminProviderController(
                new ListConfiguredProvidersInteractor(store, harness),
                new TestProviderInteractor(store, harness),
                new ProviderHttpMapper());
        var actor = new AuthenticatedUser(UUID.randomUUID(), admin.id(),
                "pessoa@creatingj.dev", Set.of(Role.ADMIN));

        var listed = controller.listProviders(actor).getBody();
        assertThat(listed).isNotNull();
        assertThat(listed.providers()).hasSize(1);
        assertThat(listed.providers().get(0).provider()).isEqualTo("zai");
        assertThat(listed.providers().get(0).privacy()).isEqualTo("NO_TRAINING");
        assertThat(listed.providers().get(0).models())
                .extracting(m -> m.modelId() + ":" + m.vision() + ":" + m.privacy())
                .containsExactly("glm-4.7-flash:false:NO_TRAINING",
                        "glm-4.6v-flash:true:NO_TRAINING");
        assertThat(listed.toString()).doesNotContain("apiKey", "baseUrl", "accountId");

        var tested = controller.testProvider("zai", actor).getBody();
        assertThat(tested).isNotNull();
        assertThat(tested.provider()).isEqualTo("zai");
        assertThat(tested.model()).isEqualTo("glm-4.7-flash");
        assertThat(tested.status()).isEqualTo("OK");
        assertThat(tested.errorKind()).isNull();
    }

    // (3) placeholder no env conta como sem chave
    @Test
    void placeholderApiKeyCountsAsNoKey() {
        for (String placeholder : List.of("__COLE_AQUI__", " __cole_aqui__ ", "__SUA_CHAVE__",
                "CHANGEME", "change-me", "<sua-chave>", "${OPENROUTER_API_KEY}",
                "your_api_key", "TODO", "", "   ")) {
            assertThat(new ProviderSettings(placeholder, "", "", "", "", "", "", 0, 0, 0, 0, "")
                    .hasApiKey()).as("placeholder %s", placeholder).isFalse();
        }
        assertThat(new ProviderSettings("sk-or-v1-chave-real", "", "", "", "", "", "",
                0, 0, 0, 0, "").hasApiKey()).isTrue();

        // OpenRouter so com placeholder nao entra no pool.
        var ai = new AiProviderProperties("https://api.trystac.com/v1", "chave-trystac",
                "z-ai/glm-5.3-flash", "qwen/qwen3.5-9b", "", false, true);
        var pool = new ProviderPoolProperties(Map.of(
                "openrouter", new ProviderSettings("__COLE_AQUI__", "", "", "", "", "", "",
                        0, 0, 0, 0, "")));
        var endpoints = ProviderPoolFactory.buildEndpoints(ai, pool, MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));
        assertThat(endpoints).extracting(ProviderEndpoint::provider)
                .containsExactly(ProviderId.TRYSTAC);
    }

    // (4) catalogo Z.ai: modelos free reais + NO_TRAINING
    @Test
    void zaiCatalogUsesRealFreeFlashModelsWithNoTrainingPrivacy() {
        var ai = new AiProviderProperties("https://api.trystac.com/v1", "chave-trystac",
                "z-ai/glm-5.3-flash", "qwen/qwen3.5-9b", "", false, true);
        var pool = new ProviderPoolProperties(Map.of(
                "zai", new ProviderSettings("chave-zai", "", "", "", "", "", "",
                        0, 0, 0, 0, "")));
        var endpoints = ProviderPoolFactory.buildEndpoints(ai, pool, MAPPER,
                Duration.ofSeconds(2), Duration.ofSeconds(5));

        var zai = endpoints.stream()
                .filter(e -> e.provider() == ProviderId.ZAI)
                .findFirst().orElseThrow();
        // chat/quality deduplicam em glm-4.7-flash (primeiro = chat padrao).
        assertThat(zai.models())
                .extracting(m -> m.modelId() + ":" + m.vision() + ":" + m.freeTier())
                .containsExactly("glm-4.7-flash:false:true",
                        "glm-4.5-flash:false:true",
                        "glm-4.6v-flash:true:true");
        assertThat(zai.models()).allSatisfy(model ->
                assertThat(model.privacy()).isEqualTo(PrivacyClass.NO_TRAINING));
        assertThat(new ArrayList<>(zai.models()).get(0).safeForSensitive()).isTrue();
    }
}
