package io.github.jvpgjava.creatingj.conversation.adapter.out.docs;

import io.github.jvpgjava.creatingj.common.domain.OfficialDocsCatalog;
import io.github.jvpgjava.creatingj.common.domain.OfficialDocsCatalog.OfficialDocSource;
import io.github.jvpgjava.creatingj.conversation.application.port.out.OfficialDocsGroundingPort;

import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

public final class HttpOfficialDocsGroundingAdapter implements OfficialDocsGroundingPort {

    private static final int MAX_SOURCES = 2;
    private static final int MAX_EXCERPT_CHARS_PER_SOURCE = 1_100;
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);
    private static final Duration HTTP_TIMEOUT = Duration.ofMillis(2_500);

    private static final Pattern SCRIPT_OR_STYLE = Pattern.compile(
            "(?is)<(?:script|style|noscript|svg|nav|footer)[^>]*>.*?</(?:script|style|noscript|svg|nav|footer)>"
    );
    private static final Pattern HTML_TAGS = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final boolean liveFetchEnabled;
    private final HttpClient httpClient;
    private final Map<String, CachedDoc> cache = new ConcurrentHashMap<>();

    public HttpOfficialDocsGroundingAdapter(boolean liveFetchEnabled) {
        this.liveFetchEnabled = liveFetchEnabled;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(HTTP_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public String fetchOfficialDocsContext(String userQuery, boolean hasProjectRag, int maxChars) {
        if (!OfficialDocsCatalog.needsOfficialDocsLookup(userQuery, hasProjectRag)) {
            return "";
        }
        List<OfficialDocSource> sources = OfficialDocsCatalog.resolveOfficialSources(userQuery, MAX_SOURCES);
        if (sources.isEmpty()) {
            return "";
        }
        int budget = maxChars <= 0 ? DEFAULT_MAX_CHARS : maxChars;
        StringBuilder out = new StringBuilder();
        out.append("# Referencias de Documentacao Oficial & Padroes (Ground Truth)\n");
        out.append("Use os dados abaixo para fundamentar a resposta sem inventar APIs; ")
                .append("se um detalhe nao constar aqui, diga com honestidade e indique a URL oficial abaixo.\n");

        for (OfficialDocSource source : sources) {
            String excerpt = liveFetchEnabled ? fetchExcerptSafely(source.url()) : "";
            StringBuilder block = new StringBuilder();
            block.append("\n## ").append(source.topic()).append('\n');
            block.append("Fonte oficial: ").append(source.url()).append('\n');
            block.append("Escopo: ").append(source.summaryHint()).append('\n');
            if (!excerpt.isBlank()) {
                block.append("Trecho oficial consultado: ").append(excerpt).append('\n');
            }
            if (out.length() + block.length() > budget) {
                break;
            }
            out.append(block);
        }
        return out.toString().trim();
    }

    private String fetchExcerptSafely(String rawUrl) {
        CachedDoc cached = cache.get(rawUrl);
        Instant now = Instant.now();
        if (cached != null && cached.expiresAt().isAfter(now)) {
            return cached.excerpt();
        }
        try {
            URI uri = URI.create(rawUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !OfficialDocsCatalog.isAllowedOfficialHost(uri.getHost())
                    || !isPublicRoutableHost(uri.getHost())) {
                return "";
            }
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(HTTP_TIMEOUT)
                    .header("User-Agent", "CreatingJ-DocsGrounding/1.0")
                    .header("Accept", "text/html,text/plain;q=0.9")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300 || response.body() == null) {
                cache.put(rawUrl, new CachedDoc("", now.plus(Duration.ofMinutes(3))));
                return "";
            }
            String clean = extractCleanText(response.body());
            cache.put(rawUrl, new CachedDoc(clean, now.plus(CACHE_TTL)));
            return clean;
        } catch (Exception ignored) {
            cache.put(rawUrl, new CachedDoc("", now.plus(Duration.ofMinutes(2))));
            return "";
        }
    }

    private static boolean isPublicRoutableHost(String host) {
        try {
            for (InetAddress addr : InetAddress.getAllByName(host)) {
                if (addr.isAnyLocalAddress()
                        || addr.isLoopbackAddress()
                        || addr.isLinkLocalAddress()
                        || addr.isSiteLocalAddress()
                        || addr.isMulticastAddress()) {
                    return false;
                }
            }
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    static String extractCleanText(String rawHtml) {
        String clipped = rawHtml.length() > 80_000 ? rawHtml.substring(0, 80_000) : rawHtml;
        String noScripts = SCRIPT_OR_STYLE.matcher(clipped).replaceAll(" ");
        String stripped = HTML_TAGS.matcher(noScripts).replaceAll(" ");
        String normalized = WHITESPACE.matcher(stripped).replaceAll(" ").trim();
        if (normalized.length() > MAX_EXCERPT_CHARS_PER_SOURCE) {
            return normalized.substring(0, MAX_EXCERPT_CHARS_PER_SOURCE - 3) + "...";
        }
        return normalized;
    }

    private record CachedDoc(String excerpt, Instant expiresAt) {
    }
}
