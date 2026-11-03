package com.jiuze.repair.auth.repository;

import com.jiuze.repair.auth.domain.AuthSession;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuthSessionRepository extends JpaRepository<AuthSession, UUID> {

    List<AuthSession> findByUserIdAndRevokedAtIsNull(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AuthSession s where s.id = :id")
    Optional<AuthSession> findByIdForUpdate(@Param("id") UUID id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            "update AuthSession s set s.revokedAt = :now, s.revocationReason = :reason "
                    + "where s.userId = :userId and s.revokedAt is null")
    int revokeAllByUserId(
            @Param("userId") UUID userId,
            @Param("now") java.time.OffsetDateTime now,
            @Param("reason") String reason);
}
