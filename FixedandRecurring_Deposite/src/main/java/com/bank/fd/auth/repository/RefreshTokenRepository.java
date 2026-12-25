package com.bank.fd.auth.repository;

import com.bank.fd.auth.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    @Query("select t.user.id from RefreshToken t where t.tokenHash = :hash")
    Optional<Long> findUserIdByHash(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from RefreshToken t where t.tokenHash = :hash")
    Optional<RefreshToken> findByHashForUpdate(@Param("hash") String hash);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.tokenFamilyId = :family")
    int revokeFamily(@Param("family") String family);

    @Modifying
    @Query("update RefreshToken t set t.revoked = true where t.user.id = :userId")
    int revokeForUser(@Param("userId") Long userId);
}
