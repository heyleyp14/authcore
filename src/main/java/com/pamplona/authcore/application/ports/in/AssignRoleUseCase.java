package com.pamplona.authcore.application.ports.in;

import com.pamplona.authcore.domain.Role;

/**
 * Puerto de entrada: asignar un rol a un usuario existente. El cambio exige
 * confirmar el codigo enviado al correo del administrador autenticado.
 */
public interface AssignRoleUseCase {
    void assignRole(String actorUsername, Long targetId, Role role, String code);
}
