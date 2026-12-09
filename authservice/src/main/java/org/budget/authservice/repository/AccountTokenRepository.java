package org.budget.authservice.repository;

import org.budget.authservice.model.AccountToken;
import org.budget.authservice.model.AccountTokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AccountTokenRepository extends JpaRepository<AccountToken, UUID> {

    Optional<AccountToken> findByTokenHash(String tokenHash);

    /** Гасит ещё не использованные токены этого типа: работать должна только последняя ссылка. */
    @Modifying(flushAutomatically = true)
    @Query("""
            update AccountToken t set t.usedAt = :now
            where t.credentialId = :credentialId and t.type = :type and t.usedAt is null""")
    int invalidateActive(@Param("credentialId") UUID credentialId, @Param("type") AccountTokenType type,
                         @Param("now") Instant now);
}
