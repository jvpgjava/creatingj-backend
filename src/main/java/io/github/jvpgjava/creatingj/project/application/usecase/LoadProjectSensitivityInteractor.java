package io.github.jvpgjava.creatingj.project.application.usecase;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.application.port.in.LoadProjectSensitivityUseCase;
import io.github.jvpgjava.creatingj.project.application.port.out.ProjectStorePort;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

public final class LoadProjectSensitivityInteractor implements LoadProjectSensitivityUseCase {

    private final ProjectStorePort projectStore;

    public LoadProjectSensitivityInteractor(ProjectStorePort projectStore) {
        this.projectStore = projectStore;
    }

    @Override
    public boolean isSensitive(UserId actorUserId, ProjectId projectId) {
        if (actorUserId == null || projectId == null || projectStore == null) {
            return false;
        }
        return projectStore.findById(projectId)
                .filter(project -> project.isOwnedBy(actorUserId))
                .map(project -> project.sensitive())
                .orElse(false);
    }
}
