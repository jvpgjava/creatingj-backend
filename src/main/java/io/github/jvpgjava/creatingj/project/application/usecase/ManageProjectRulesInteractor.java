package io.github.jvpgjava.creatingj.project.application.usecase;

import io.github.jvpgjava.creatingj.common.application.port.out.ClockPort;
import io.github.jvpgjava.creatingj.common.domain.DomainException;
import io.github.jvpgjava.creatingj.common.domain.ErrorCode;
import io.github.jvpgjava.creatingj.common.domain.PromptSecurityGuard;
import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.application.port.in.ManageProjectRulesUseCase;
import io.github.jvpgjava.creatingj.project.application.port.out.ProjectRuleStorePort;
import io.github.jvpgjava.creatingj.project.application.port.out.ProjectStorePort;
import io.github.jvpgjava.creatingj.project.domain.Project;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRule;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleContextFormatter;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleId;

import java.util.List;
import java.util.Optional;

public final class ManageProjectRulesInteractor implements ManageProjectRulesUseCase {

    private static final int MAX_RULES_PER_PROJECT = 80;

    private final ProjectStorePort projectStore;
    private final ProjectRuleStorePort ruleStore;
    private final ClockPort clock;

    public ManageProjectRulesInteractor(
            ProjectStorePort projectStore,
            ProjectRuleStorePort ruleStore,
            ClockPort clock
    ) {
        this.projectStore = projectStore;
        this.ruleStore = ruleStore;
        this.clock = clock;
    }

    @Override
    public List<ProjectRule> list(UserId ownerUserId, ProjectId projectId) {
        requireOwnedProject(ownerUserId, projectId);
        return ruleStore.findByProjectOrderByPriority(projectId, ownerUserId);
    }

    @Override
    public ProjectRule create(CreateRuleCommand command) {
        if (command == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Comando obrigatorio.");
        }
        requireOwnedProject(command.ownerUserId(), command.projectId());
        guardSafeRule(command.title(), command.content());

        List<ProjectRule> existing = ruleStore.findByProjectOrderByPriority(
                command.projectId(), command.ownerUserId());
        if (existing.size() >= MAX_RULES_PER_PROJECT) {
            throw new DomainException(
                    ErrorCode.CONFLICT,
                    "Limite maximo de " + MAX_RULES_PER_PROJECT + " regras por projeto atingido."
            );
        }

        ProjectRule candidate = ProjectRule.create(
                ProjectRuleId.random(),
                command.projectId(),
                command.ownerUserId(),
                command.category(),
                command.title(),
                command.content(),
                command.priority(),
                clock.now()
        );
        Optional<ProjectRule> duplicate = ruleStore.findByProjectAndContentHash(
                command.projectId(), candidate.contentHash());
        if (duplicate.isPresent()) {
            return duplicate.get();
        }
        return ruleStore.save(candidate);
    }

    @Override
    public ProjectRule update(UpdateRuleCommand command) {
        if (command == null) {
            throw new DomainException(ErrorCode.VALIDATION_ERROR, "Comando obrigatorio.");
        }
        requireOwnedProject(command.ownerUserId(), command.projectId());
        ProjectRule current = ruleStore.findByIdAndProject(
                        command.ruleId(), command.projectId(), command.ownerUserId())
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Regra do projeto nao encontrada."));
        guardSafeRule(command.title(), command.content());

        ProjectRule updated = current.update(
                command.category(),
                command.title(),
                command.content(),
                command.priority(),
                command.enabled(),
                clock.now()
        );
        return ruleStore.save(updated);
    }

    @Override
    public void delete(UserId ownerUserId, ProjectId projectId, ProjectRuleId ruleId) {
        requireOwnedProject(ownerUserId, projectId);
        ruleStore.findByIdAndProject(ruleId, projectId, ownerUserId)
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Regra do projeto nao encontrada."));
        ruleStore.deleteByIdAndProject(ruleId, projectId, ownerUserId);
    }

    @Override
    public String formatActiveRules(UserId ownerUserId, ProjectId projectId, int maxChars) {
        if (ownerUserId == null || projectId == null) {
            return "";
        }
        Optional<Project> project = projectStore.findById(projectId)
                .filter(candidate -> candidate.isOwnedBy(ownerUserId));
        if (project.isEmpty()) {
            return "";
        }
        List<ProjectRule> enabled = ruleStore.findEnabledByProject(projectId, ownerUserId);
        return ProjectRuleContextFormatter.formatForPrompt(project.get().name(), enabled, maxChars);
    }

    private Project requireOwnedProject(UserId ownerUserId, ProjectId projectId) {
        return projectStore.findById(projectId)
                .filter(candidate -> candidate.isOwnedBy(ownerUserId))
                .orElseThrow(() -> new DomainException(ErrorCode.NOT_FOUND, "Projeto nao encontrado."));
    }

    private static void guardSafeRule(String title, String content) {
        String combined = (title == null ? "" : title) + "\n" + (content == null ? "" : content);
        if (PromptSecurityGuard.inspectInput(combined).blocked()) {
            throw new DomainException(
                    ErrorCode.VALIDATION_ERROR,
                    "Conteudo da regra bloqueado pelas politicas de seguranca."
            );
        }
    }
}
