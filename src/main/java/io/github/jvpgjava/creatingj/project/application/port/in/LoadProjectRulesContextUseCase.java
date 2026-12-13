package io.github.jvpgjava.creatingj.project.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleContextFormatter;

public interface LoadProjectRulesContextUseCase {

    LoadProjectRulesContextUseCase NOOP = (ownerUserId, projectId, maxChars) -> "";

    String formatActiveRules(UserId ownerUserId, ProjectId projectId, int maxChars);

    default String formatActiveRules(UserId ownerUserId, ProjectId projectId) {
        return formatActiveRules(ownerUserId, projectId, ProjectRuleContextFormatter.DEFAULT_MAX_CONTEXT_CHARS);
    }
}
