package io.github.jvpgjava.creatingj.common.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class OfficialDocsCatalog {

    private static final List<CatalogEntry> ENTRIES = List.of(
            // Languages & Runtimes
            entry("Java (OpenJDK)", "https://docs.oracle.com/en/java/javase/", "docs.oracle.com",
                    "API oficial Java SE, records, pattern matching, virtual threads e Collections.",
                    "java", "jdk", "openjdk", "jvm", "maven", "gradle"),
            entry("Spring Boot / Spring Framework", "https://docs.spring.io/spring-boot/index.html", "docs.spring.io",
                    "Documentacao oficial Spring Boot, Spring Security, JDBC, WebMVC e Actuator.",
                    "spring", "spring boot", "springboot", "webflux", "spring security", "flyway"),
            entry("Python", "https://docs.python.org/3/", "docs.python.org",
                    "Documentacao oficial Python 3, typing, asyncio, dataclasses e stdlib.",
                    "python", "pydantic", "pip", "uv", "poetry"),
            entry("Django", "https://docs.djangoproject.com/en/stable/", "docs.djangoproject.com",
                    "Documentacao oficial Django ORM, views, migrations, DRF e seguranca.",
                    "django", "drf", "django rest"),
            entry("FastAPI", "https://fastapi.tiangolo.com/", "fastapi.tiangolo.com",
                    "Documentacao oficial FastAPI, dependency injection, Pydantic e OpenAPI.",
                    "fastapi", "starlette", "uvicorn"),
            entry("TypeScript", "https://www.typescriptlang.org/docs/", "www.typescriptlang.org",
                    "Documentacao oficial TypeScript, generics, utility types e strict mode.",
                    "typescript", "tsconfig", ".ts"),
            entry("Angular", "https://angular.dev/overview", "angular.dev",
                    "Documentacao oficial Angular standalone components, signals, zoneless e routing.",
                    "angular", "rxjs", "ngrx"),
            entry("React", "https://react.dev/reference/react", "react.dev",
                    "Documentacao oficial React hooks, Server Components e state management.",
                    "react", "jsx", "tsx", "hooks"),
            entry("Next.js", "https://nextjs.org/docs", "nextjs.org",
                    "Documentacao oficial Next.js App Router, Server Actions e caching.",
                    "next.js", "nextjs"),
            entry("NestJS", "https://docs.nestjs.com/", "docs.nestjs.com",
                    "Documentacao oficial NestJS modules, providers, guards e pipes.",
                    "nestjs", "nest.js"),
            entry("Node.js", "https://nodejs.org/docs/latest/api/", "nodejs.org",
                    "Documentacao oficial Node.js APIs nativas, streams, crypto e test runner.",
                    "node.js", "nodejs", "express", "fastify"),
            entry("Rust", "https://doc.rust-lang.org/book/", "doc.rust-lang.org",
                    "Documentacao oficial Rust ownership, lifetimes, traits, async e Cargo.",
                    "rust", "cargo", "tokio", "axum", "actix", "egui", "eframe"),
            entry("Go", "https://go.dev/doc/", "go.dev",
                    "Documentacao oficial Go, goroutines, channels, interfaces e stdlib.",
                    "golang", " go ", "gin", "fiber", "echo"),
            entry("C# / .NET", "https://learn.microsoft.com/en-us/dotnet/", "learn.microsoft.com",
                    "Documentacao oficial .NET, ASP.NET Core, Entity Framework e Minimal APIs.",
                    "c#", "csharp", "dotnet", ".net", "aspnet", "asp.net"),
            entry("Kotlin", "https://kotlinlang.org/docs/home.html", "kotlinlang.org",
                    "Documentacao oficial Kotlin, coroutines, null-safety e Ktor.",
                    "kotlin", "ktor", "jetpack"),
            entry("Flutter / Dart", "https://docs.flutter.dev/", "docs.flutter.dev",
                    "Documentacao oficial Flutter widgets, state, navigation e Dart.",
                    "flutter", "dart"),
            entry("PHP / Laravel", "https://laravel.com/docs", "laravel.com",
                    "Documentacao oficial Laravel Eloquent, routing, queues e validation.",
                    "laravel", "php", "symfony"),
            entry("Ruby on Rails", "https://guides.rubyonrails.org/", "guides.rubyonrails.org",
                    "Guias oficiais Ruby on Rails ActiveRecord, MVC e seguranca.",
                    "rails", "ruby on rails", "ruby"),
            // Databases & Infra
            entry("PostgreSQL", "https://www.postgresql.org/docs/current/", "www.postgresql.org",
                    "Documentacao oficial PostgreSQL, indices, transacoes, CTEs, EXPLAIN e pgvector.",
                    "postgres", "postgresql", "pgvector", "psql", "sql"),
            entry("Redis", "https://redis.io/docs/latest/", "redis.io",
                    "Documentacao oficial Redis estruturas de dados, cache, pub/sub e streams.",
                    "redis", "valkey"),
            entry("Docker", "https://docs.docker.com/", "docs.docker.com",
                    "Documentacao oficial Dockerfiles multi-stage, Compose e seguranca de containers.",
                    "docker", "dockerfile", "compose"),
            entry("Kubernetes", "https://kubernetes.io/docs/home/", "kubernetes.io",
                    "Documentacao oficial Kubernetes Deployments, Services, Ingress e probes.",
                    "kubernetes", "k8s", "helm"),
            // Testing & Performance
            entry("Playwright / E2E Testing", "https://playwright.dev/docs/intro", "playwright.dev",
                    "Documentacao oficial Playwright locators, auto-waiting, assertions e trace viewer.",
                    "playwright", "e2e", "locator", "end-to-end", "cdp"),
            entry("JUnit 5", "https://junit.org/junit5/docs/current/user-guide/", "junit.org",
                    "Documentacao oficial JUnit 5 testes parametrizados, lifecycle e extensoes.",
                    "junit", "mockito", "assertj", "archunit"),
            entry("Pytest", "https://docs.pytest.org/en/stable/", "docs.pytest.org",
                    "Documentacao oficial Pytest fixtures, parametrize e mocking.",
                    "pytest"),
            entry("Vitest / Jest", "https://vitest.dev/guide/", "vitest.dev",
                    "Documentacao oficial Vitest/Jest testes unitarios e de componentes JS/TS.",
                    "vitest", "jest"),
            entry("Performance & Load Testing (JMeter / k6)", "https://jmeter.apache.org/usermanual/index.html",
                    "jmeter.apache.org",
                    "Boas praticas de testes de carga, ramp-up, percentis p95/p99, throughput e SLA.",
                    "jmeter", "performance", "carga", "stress", "load test", "k6", "latencia", "p95", "p99"),
            // Architecture, Design Patterns & Design Systems
            entry("Design Patterns (GoF & Arquitetura)", "https://refactoring.guru/design-patterns",
                    "refactoring.guru",
                    "Catalogo de Design Patterns criacionais, estruturais e comportamentais com trade-offs.",
                    "design pattern", "padrao de projeto", "padroes de projeto", "strategy", "factory",
                    "observer", "adapter", "decorator", "facade", "repository", "singleton", "builder", "solid"),
            entry("Arquitetura de Software (Martin Fowler)", "https://martinfowler.com/architecture/",
                    "martinfowler.com",
                    "Referencias canonicas de Clean/Hexagonal Architecture, DDD, CQRS, Event-Driven e Refactoring.",
                    "arquitetura", "hexagonal", "clean architecture", "ddd", "cqrs", "event driven",
                    "microservico", "monolito modular", "outbox", "saga", "circuit breaker"),
            entry("Design Systems & Acessibilidade (WCAG / Material 3 / MDN)",
                    "https://m3.material.io/foundations", "m3.material.io",
                    "Tokens de design, contraste, hierarquia tipografica, componentes acessiveis e WCAG 2.2.",
                    "design system", "design token", "wcag", "acessibilidade", "material", "ui/ux",
                    "interface", "componente visual", "usabilidade"),
            entry("OWASP Security Cheatsheets", "https://cheatsheetseries.owasp.org/",
                    "cheatsheetseries.owasp.org",
                    "Guias oficiais OWASP para autenticacao, CSRF, SSRF, XSS, SQLi e hardening de APIs.",
                    "owasp", "seguranca", "ssrf", "csrf", "xss", "sqli", "idor", "oauth", "pkce", "jwt")
    );

    private static final Set<String> ALLOWED_HOSTS = buildAllowedHosts();

    private OfficialDocsCatalog() {
    }

    public static List<OfficialDocSource> resolveOfficialSources(String query, int maxSources) {
        if (query == null || query.isBlank() || maxSources <= 0) {
            return List.of();
        }
        String norm = " " + PromptSecurityGuard.normalize(query) + " ";
        List<OfficialDocSource> matched = new ArrayList<>();
        for (CatalogEntry entry : ENTRIES) {
            if (matchesAnyKeyword(norm, entry.keywords())) {
                matched.add(new OfficialDocSource(entry.topic(), entry.url(), entry.summaryHint()));
                if (matched.size() >= maxSources) {
                    break;
                }
            }
        }
        return List.copyOf(matched);
    }

    public static boolean isAllowedOfficialHost(String host) {
        if (host == null || host.isBlank()) {
            return false;
        }
        return ALLOWED_HOSTS.contains(host.trim().toLowerCase(Locale.ROOT));
    }

    public static boolean needsOfficialDocsLookup(String query, boolean hasProjectRag) {
        if (query == null || query.isBlank()) {
            return false;
        }
        List<OfficialDocSource> sources = resolveOfficialSources(query, 1);
        if (sources.isEmpty()) {
            return false;
        }
        if (!hasProjectRag) {
            return true;
        }
        String norm = PromptSecurityGuard.normalize(query);
        return norm.contains("documentacao")
                || norm.contains("oficial")
                || norm.contains("versao")
                || norm.contains("design pattern")
                || norm.contains("design system")
                || norm.contains("arquitetura")
                || norm.contains("como funciona")
                || norm.contains("melhor pratica")
                || norm.contains("boas praticas")
                || norm.contains("diferenca entre");
    }

    private static boolean matchesAnyKeyword(String normalizedPadded, List<String> keywords) {
        for (String kw : keywords) {
            if (normalizedPadded.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> buildAllowedHosts() {
        Set<String> hosts = new LinkedHashSet<>();
        for (CatalogEntry e : ENTRIES) {
            hosts.add(e.host().toLowerCase(Locale.ROOT));
        }
        return Set.copyOf(hosts);
    }

    private static CatalogEntry entry(
            String topic,
            String url,
            String host,
            String summaryHint,
            String... keywords
    ) {
        return new CatalogEntry(topic, url, host, summaryHint, List.of(keywords));
    }

    private record CatalogEntry(
            String topic,
            String url,
            String host,
            String summaryHint,
            List<String> keywords
    ) {
    }

    public record OfficialDocSource(
            String topic,
            String url,
            String summaryHint
    ) {
    }
}
