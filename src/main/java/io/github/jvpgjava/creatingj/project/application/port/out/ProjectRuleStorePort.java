package io.github.jvpgjava.creatingj.project.application.port.out;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRule;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleId;

import java.util.List;
import java.util.Optional;

public interface ProjectRuleStorePort {

    ProjectRule save(ProjectRule rule);

    Optional<ProjectRule> findByIdAndProject(ProjectRuleId ruleId, ProjectId projectId, UserId ownerUserId);

    Optional<ProjectRule> findByProjectAndContentHash(ProjectId projectId, String contentHash);

    List<ProjectRule> findByProjectOrderByPriority(ProjectId projectId, UserId ownerUserId);

    List<ProjectRule> findEnabledByProject(ProjectId projectId, UserId ownerUserId);

    void deleteByIdAndProject(ProjectRuleId ruleId, ProjectId projectId, UserId ownerUserId);
}
