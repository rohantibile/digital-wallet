package com.rohan.wallet;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "transactions")
public class Transaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long initiatorId;
    private String idempotencyKey;
    private Long fromWalletId;
    private Long toWalletId;
    private BigDecimal amount;
    private Instant createdAt;

    protected Transaction() {}
    public Transaction(Long initiatorId, String key, Long fromWalletId, Long toWalletId, BigDecimal amount) {
        this.initiatorId = initiatorId;
        this.idempotencyKey = key;
        this.fromWalletId = fromWalletId;
        this.toWalletId = toWalletId;
        this.amount = amount;
        this.createdAt = Instant.now();
    }
    public Long getId() { return id; }
    public Long getFromWalletId() { return fromWalletId; }
    public Long getToWalletId() { return toWalletId; }
    public BigDecimal getAmount() { return amount; }
    public Instant getCreatedAt() { return createdAt; }
}
