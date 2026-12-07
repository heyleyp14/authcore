package com.pamplona.authcore.application.ports.in;

/**
 * Puerto de entrada: solicitar un reto (codigo por correo) para confirmar un
 * cambio de rol sensible. Requiere la contrasena del administrador autenticado.
 */
public interface RequestRoleChangeUseCase {
    RoleChangeChallengeResult requestRoleChange(String actorUsername, Long targetId, String rawPassword);
}
