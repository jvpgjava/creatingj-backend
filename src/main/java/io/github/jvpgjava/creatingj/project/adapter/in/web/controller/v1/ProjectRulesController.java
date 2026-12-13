package io.github.jvpgjava.creatingj.project.adapter.in.web.controller.v1;

import io.github.jvpgjava.creatingj.identity.adapter.in.web.security.AuthenticatedUser;
import io.github.jvpgjava.creatingj.project.adapter.in.web.apidocs.v1.ProjectRulesApiDocs;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.CreateProjectRuleRequest;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.ProjectRuleResponse;
import io.github.jvpgjava.creatingj.project.adapter.in.web.dto.v1.UpdateProjectRuleRequest;
import io.github.jvpgjava.creatingj.project.application.port.in.ManageProjectRulesUseCase;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleCategory;
import io.github.jvpgjava.creatingj.project.domain.ProjectRuleId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/rules")
public final class ProjectRulesController implements ProjectRulesApiDocs {

    private final ManageProjectRulesUseCase manageRules;

    public ProjectRulesController(ManageProjectRulesUseCase manageRules) {
        this.manageRules = manageRules;
    }

    @Override
    @GetMapping
    public ResponseEntity<ProjectRuleResponse.ProjectRulesListResponse> list(
            @PathVariable String projectId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        var items = manageRules.list(actor.id(), ProjectId.parse(projectId)).stream()
                .map(ProjectRuleResponse::from)
                .toList();
        return ResponseEntity.ok(new ProjectRuleResponse.ProjectRulesListResponse(items));
    }

    @Override
    @PostMapping
    public ResponseEntity<ProjectRuleResponse> create(
            @PathVariable String projectId,
            @Valid @RequestBody CreateProjectRuleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        var created = manageRules.create(new ManageProjectRulesUseCase.CreateRuleCommand(
                actor.id(),
                ProjectId.parse(projectId),
                ProjectRuleCategory.parseOrDefault(request.category()),
                request.title(),
                request.content(),
                request.priority()
        ));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectRuleResponse.from(created));
    }

    @Override
    @PutMapping("/{ruleId}")
    public ResponseEntity<ProjectRuleResponse> update(
            @PathVariable String projectId,
            @PathVariable String ruleId,
            @Valid @RequestBody UpdateProjectRuleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        ProjectRuleCategory category = (request.category() == null || request.category().isBlank())
                ? null
                : ProjectRuleCategory.parseOrDefault(request.category());
        var updated = manageRules.update(new ManageProjectRulesUseCase.UpdateRuleCommand(
                actor.id(),
                ProjectId.parse(projectId),
                ProjectRuleId.parse(ruleId),
                category,
                request.title(),
                request.content(),
                request.priority(),
                request.enabled()
        ));
        return ResponseEntity.ok(ProjectRuleResponse.from(updated));
    }

    @Override
    @DeleteMapping("/{ruleId}")
    public ResponseEntity<Void> delete(
            @PathVariable String projectId,
            @PathVariable String ruleId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        manageRules.delete(actor.id(), ProjectId.parse(projectId), ProjectRuleId.parse(ruleId));
        return ResponseEntity.noContent().build();
    }
}
