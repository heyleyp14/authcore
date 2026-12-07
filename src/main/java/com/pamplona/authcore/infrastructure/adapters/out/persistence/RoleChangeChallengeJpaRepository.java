package com.pamplona.authcore.infrastructure.adapters.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RoleChangeChallengeJpaRepository extends JpaRepository<RoleChangeChallengeJpaEntity, Long> {

    Optional<RoleChangeChallengeJpaEntity> findFirstByActorIdAndTargetIdOrderByCreatedAtDescIdDesc(
            Long actorId, Long targetId);

    Optional<RoleChangeChallengeJpaEntity> findFirstByActorIdAndTargetIdAndUsedAtIsNullOrderByCreatedAtDescIdDesc(
            Long actorId, Long targetId);

    List<RoleChangeChallengeJpaEntity> findByActorIdAndTargetIdAndUsedAtIsNull(Long actorId, Long targetId);
}
