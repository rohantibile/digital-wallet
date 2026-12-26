package com.rohan.wallet;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface WalletRepository extends JpaRepository<Wallet, Long> {
    /** Returns only the id, so no stale entity is cached before the row is locked. */
    @Query("select w.id from Wallet w where w.userId = :userId")
    Optional<Long> findIdByUserId(Long userId);

    Optional<Wallet> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.id = :id")
    Wallet lockById(Long id);
}
