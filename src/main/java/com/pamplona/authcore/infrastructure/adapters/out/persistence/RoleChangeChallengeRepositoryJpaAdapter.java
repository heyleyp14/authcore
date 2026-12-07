package com.pamplona.authcore.infrastructure.adapters.out.persistence;

import com.pamplona.authcore.application.ports.out.RoleChangeChallengeRepositoryPort;
import com.pamplona.authcore.domain.RoleChangeChallenge;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Adaptador de salida: implementa RoleChangeChallengeRepositoryPort con JPA.
 * Es el UNICO lugar donde se traduce entre el dominio y la entidad JPA.
 */
@Component
public class RoleChangeChallengeRepositoryJpaAdapter implements RoleChangeChallengeRepositoryPort {

    private final RoleChangeChallengeJpaRepository jpaRepository;

    public RoleChangeChallengeRepositoryJpaAdapter(RoleChangeChallengeJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public RoleChangeChallenge save(RoleChangeChallenge challenge) {
        return toDomain(jpaRepository.save(toEntity(challenge)));
    }

    @Override
    public Optional<RoleChangeChallenge> findLatestByActorIdAndTargetId(Long actorId, Long targetId) {
        return jpaRepository.findFirstByActorIdAndTargetIdOrderByCreatedAtDescIdDesc(actorId, targetId)
                .map(this::toDomain);
    }

    @Override
    public Optional<RoleChangeChallenge> findLatestUnusedByActorIdAndTargetId(Long actorId, Long targetId) {
        return jpaRepository
                .findFirstByActorIdAndTargetIdAndUsedAtIsNullOrderByCreatedAtDescIdDesc(actorId, targetId)
                .map(this::toDomain);
    }

    @Override
    public void invalidateActiveByActorIdAndTargetId(Long actorId, Long targetId, Instant usedAt) {
        List<RoleChangeChallengeJpaEntity> active =
                jpaRepository.findByActorIdAndTargetIdAndUsedAtIsNull(actorId, targetId);
        if (active.isEmpty()) {
            return;
        }
        active.forEach(entity -> entity.setUsedAt(usedAt));
        jpaRepository.saveAll(active);
    }

    private RoleChangeChallengeJpaEntity toEntity(RoleChangeChallenge challenge) {
        return new RoleChangeChallengeJpaEntity(challenge.getId(), challenge.getActorId(),
                challenge.getTargetId(), challenge.getCodeHash(), challenge.getExpiresAt(),
                challenge.getAttempts(), challenge.getUsedAt(), challenge.getCreatedAt());
    }

    private RoleChangeChallenge toDomain(RoleChangeChallengeJpaEntity entity) {
        return new RoleChangeChallenge(entity.getId(), entity.getActorId(), entity.getTargetId(),
                entity.getCodeHash(), entity.getExpiresAt(), entity.getAttempts(), entity.getUsedAt(),
                entity.getCreatedAt());
    }
}
