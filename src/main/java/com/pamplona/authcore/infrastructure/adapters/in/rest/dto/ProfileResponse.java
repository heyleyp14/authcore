package com.pamplona.authcore.infrastructure.adapters.in.rest.dto;

import com.pamplona.authcore.domain.Role;
import com.pamplona.authcore.domain.User;

import java.util.Set;

/**
 * Perfil del usuario autenticado. A diferencia de la lista de usuarios, aqui si
 * se exponen el correo y su estado de verificacion para el propio usuario.
 */
public record ProfileResponse(Long id, String username, Set<Role> roles, String imageUrl,
                              String email, boolean emailVerified) {
    public static ProfileResponse from(User user) {
        return new ProfileResponse(user.getId(), user.getUsername(), user.getRoles(), user.getImageUrl(),
                user.getEmail(), user.isEmailVerified());
    }
}
