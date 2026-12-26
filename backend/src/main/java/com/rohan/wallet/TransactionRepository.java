package com.rohan.wallet;

import java.util.Optional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findByInitiatorIdAndIdempotencyKey(Long initiatorId, String idempotencyKey);
    Page<Transaction> findByFromWalletIdOrToWalletId(Long from, Long to, Pageable pageable);
}
