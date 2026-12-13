package io.github.jvpgjava.creatingj.project.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRule;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleCategory;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleId;

import java.util.List;

public interface ManageProjectRulesUseCase extends LoadProjectRulesContextUseCase {

    List<ProjectRule> list(UserId ownerUserId, ProjectId projectId);

    ProjectRule create(CreateRuleCommand command);

    ProjectRule update(UpdateRuleCommand command);

    void delete(UserId ownerUserId, ProjectId projectId, ProjectRuleId ruleId);

    record CreateRuleCommand(
            UserId ownerUserId,
            ProjectId projectId,
            ProjectRuleCategory category,
            String title,
            String content,
            Integer priority
    ) {
    }

    record UpdateRuleCommand(
            UserId ownerUserId,
            ProjectId projectId,
            ProjectRuleId ruleId,
            ProjectRuleCategory category,
            String title,
            String content,
            Integer priority,
            Boolean enabled
    ) {
    }
}
