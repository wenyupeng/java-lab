package com.jiuze.repair.auth.repository;

import com.jiuze.repair.auth.domain.LoginAttempt;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, UUID> {
    long countByUsernameHashAndSuccessfulFalseAndAttemptedAtAfter(
            String usernameHash, OffsetDateTime since);

    long countBySourceHashAndSuccessfulFalseAndAttemptedAtAfter(
            String sourceHash, OffsetDateTime since);

    long deleteByAttemptedAtBefore(OffsetDateTime before);
}
