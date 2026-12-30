package io.github.jvpgjava.creatingj.project.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.Project;

public interface CreateProjectUseCase {

    Project execute(Command command);

    record Command(UserId actorUserId, String name, String slug, String description, boolean sensitive) {

        public Command(UserId actorUserId, String name, String slug, String description) {
            this(actorUserId, name, slug, description, false);
        }
    }
}
