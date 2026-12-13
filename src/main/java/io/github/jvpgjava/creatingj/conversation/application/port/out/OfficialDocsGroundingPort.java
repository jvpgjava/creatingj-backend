package io.github.jvpgjava.creatingj.conversation.application.port.out;

public interface OfficialDocsGroundingPort {

    int DEFAULT_MAX_CHARS = 3_000;

    OfficialDocsGroundingPort NOOP = (userQuery, hasProjectRag, maxChars) -> "";

    String fetchOfficialDocsContext(String userQuery, boolean hasProjectRag, int maxChars);

    default String fetchOfficialDocsContext(String userQuery, boolean hasProjectRag) {
        return fetchOfficialDocsContext(userQuery, hasProjectRag, DEFAULT_MAX_CHARS);
    }
}
