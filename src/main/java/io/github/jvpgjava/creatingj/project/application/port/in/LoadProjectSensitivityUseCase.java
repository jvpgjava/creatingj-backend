package io.github.jvpgjava.creatingj.project.application.port.in;

import io.github.jvpgjava.creatingj.identity.domain.UserId;
import io.github.jvpgjava.creatingj.project.domain.ProjectId;

/**
 * Diz se o projeto do usuario e sensivel, para o harness restringir os
 * provedores aos que nao treinam com os dados. Projeto de outro dono ou
 * inexistente conta como nao sensivel aqui (a autorizacao do fluxo
 * principal continua valendo nas outras consultas).
 */
public interface LoadProjectSensitivityUseCase {

    LoadProjectSensitivityUseCase NOOP = (actorUserId, projectId) -> false;

    boolean isSensitive(UserId actorUserId, ProjectId projectId);
}
