package io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1;

import io.github.jvpgjava.creatingj.project.domain.ProjectRule;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Regra de negocio ou padrao de codigo do projeto")
public record ProjectRuleResponse(
        String id,
        String projectId,
        String category,
        String categoryLabel,
        String title,
        String content,
        int priority,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {

    public static ProjectRuleResponse from(ProjectRule rule) {
        return new ProjectRuleResponse(
                rule.id().value().toString(),
                rule.projectId().value().toString(),
                rule.category().name(),
                rule.category().label(),
                rule.title(),
                rule.content(),
                rule.priority(),
                rule.enabled(),
                rule.createdAt(),
                rule.updatedAt()
        );
    }

    public record ProjectRulesListResponse(List<ProjectRuleResponse> items) {
    }
}
