package com.pamplona.authcore.infrastructure.adapters.out.persistence;

import com.pamplona.authcore.domain.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, Long> {
    Optional<UserJpaEntity> findByUsername(String username);

    Optional<UserJpaEntity> findByEmail(String email);

    Optional<UserJpaEntity> findByVerificationTokenHash(String verificationTokenHash);

    @Query(value = "select u from UserJpaEntity u where (:patron is null or lower(u.username) like :patron)"
            + " and (:rol is null or :rol member of u.roles)",
            countQuery = "select count(u) from UserJpaEntity u where (:patron is null or lower(u.username) like :patron)"
                    + " and (:rol is null or :rol member of u.roles)")
    Page<UserJpaEntity> buscar(@Param("patron") String patron, @Param("rol") Role rol, Pageable pageable);
}
