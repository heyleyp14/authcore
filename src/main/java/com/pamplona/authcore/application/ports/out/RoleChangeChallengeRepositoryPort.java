package com.pamplona.authcore.application.ports.out;

import com.pamplona.authcore.domain.RoleChangeChallenge;

import java.time.Instant;
import java.util.Optional;

/**
 * Puerto de salida: persistencia de retos de cambio de rol. La aplicacion solo
 * conoce esta interfaz; la implementacion JPA vive en infrastructure.
 */
public interface RoleChangeChallengeRepositoryPort {

    RoleChangeChallenge save(RoleChangeChallenge challenge);

    /** Reto mas reciente de un actor para un objetivo, sin importar si ya se uso. */
    Optional<RoleChangeChallenge> findLatestByActorIdAndTargetId(Long actorId, Long targetId);

    /** Reto mas reciente que aun no se ha usado ni invalidado. */
    Optional<RoleChangeChallenge> findLatestUnusedByActorIdAndTargetId(Long actorId, Long targetId);

    /** Marca como usados (invalida) todos los retos activos de un actor para un objetivo. */
    void invalidateActiveByActorIdAndTargetId(Long actorId, Long targetId, Instant usedAt);
}
