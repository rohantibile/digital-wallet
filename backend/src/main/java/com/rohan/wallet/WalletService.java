package com.rohan.wallet;

import java.math.BigDecimal;
import java.util.Objects;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {
    private final WalletRepository wallets;
    private final TransactionRepository transactions;
    private final UserRepository users;

    public WalletService(WalletRepository wallets, TransactionRepository transactions, UserRepository users) {
        this.wallets = wallets;
        this.transactions = transactions;
        this.users = users;
    }

    /** Mock top-up: no real payment gateway is involved. */
    @Transactional
    public Transaction topUp(Long userId, BigDecimal amount, String key) {
        Wallet wallet = wallets.lockById(walletId(userId));
        var previous = transactions.findByInitiatorIdAndIdempotencyKey(userId, key);
        if (previous.isPresent()) return replay(previous.get(), null, wallet.getId(), amount);
        wallet.credit(amount);
        return transactions.save(new Transaction(userId, key, null, wallet.getId(), amount));
    }

    @Transactional
    public Transaction transfer(Long userId, String toEmail, BigDecimal amount, String key) {
        User recipient = users.findByEmail(toEmail.trim().toLowerCase())
                .orElseThrow(() -> ApiException.notFound("Recipient not found"));
        if (recipient.getId().equals(userId)) throw ApiException.badRequest("Cannot send money to yourself");

        Long fromId = walletId(userId);
        Long toId = walletId(recipient.getId());
        // Always lock the lower id first, so A->B and B->A cannot deadlock.
        Wallet first = wallets.lockById(Math.min(fromId, toId));
        Wallet second = wallets.lockById(Math.max(fromId, toId));
        Wallet from = first.getId().equals(fromId) ? first : second;
        Wallet to = from == first ? second : first;

        // Checked after locking: a concurrent retry waits here, then sees the committed row.
        var previous = transactions.findByInitiatorIdAndIdempotencyKey(userId, key);
        if (previous.isPresent()) return replay(previous.get(), fromId, toId, amount);

        from.debit(amount);
        to.credit(amount);
        return transactions.save(new Transaction(userId, key, fromId, toId, amount));
    }

    @Transactional(readOnly = true)
    public BigDecimal balance(Long userId) {
        return wallets.findByUserId(userId).orElseThrow(() -> ApiException.notFound("Wallet not found")).getBalance();
    }

    @Transactional(readOnly = true)
    public Page<Transaction> history(Long userId, int page, int size) {
        Long id = walletId(userId);
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Direction.DESC, "id"));
        return transactions.findByFromWalletIdOrToWalletId(id, id, pageable);
    }

    public Long walletId(Long userId) {
        return wallets.findIdByUserId(userId).orElseThrow(() -> ApiException.notFound("Wallet not found"));
    }

    private Transaction replay(Transaction tx, Long fromId, Long toId, BigDecimal amount) {
        boolean same = Objects.equals(tx.getFromWalletId(), fromId)
                && tx.getToWalletId().equals(toId)
                && tx.getAmount().compareTo(amount) == 0;
        if (!same) throw ApiException.conflict("Idempotency key already used for a different request");
        return tx;
    }
}
