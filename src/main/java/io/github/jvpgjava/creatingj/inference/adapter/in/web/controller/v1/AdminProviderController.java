package io.github.jvpgjava.creatingj.inference.adapter.in.web.controller.v1;

import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.apidocs.v1.AdminProviderApiDocs;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ConfiguredProvidersResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.dto.v1.ProviderTestResponse;
import io.github.jvpgjava.creatingj.inference.adapter.in.web.mapper.v1.ProviderHttpMapper;
import io.github.jvpgjava.creatingj.inference.application.port.in.ListConfiguredProvidersUseCase;
import io.github.jvpgjava.creatingj.inference.application.port.in.TestProviderUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin do pool de provedores. A borda ja exige role ADMIN em
 * {@code /api/v1/admin/**} (SecurityConfig) e os casos de uso reconferem
 * o ator, como no AdminUsageController. Chaves vivem so no env do
 * servidor: nada aqui devolve segredo.
 */
@RestController
@RequestMapping("/api/v1/admin/providers")
public final class AdminProviderController implements AdminProviderApiDocs {

    private final ListConfiguredProvidersUseCase listConfiguredProviders;
    private final TestProviderUseCase testProvider;
    private final ProviderHttpMapper mapper;

    public AdminProviderController(
            ListConfiguredProvidersUseCase listConfiguredProviders,
            TestProviderUseCase testProvider,
            ProviderHttpMapper mapper
    ) {
        this.listConfiguredProviders = listConfiguredProviders;
        this.testProvider = testProvider;
        this.mapper = mapper;
    }

    @Override
    @GetMapping
    public ResponseEntity<ConfiguredProvidersResponse> listProviders(
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(mapper.toProvidersResponse(listConfiguredProviders.execute(actor.id())));
    }

    @Override
    @PostMapping("/{providerId}/test")
    public ResponseEntity<ProviderTestResponse> testProvider(
            @PathVariable String providerId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(mapper.toTestResponse(testProvider.execute(actor.id(), providerId)));
    }
}
