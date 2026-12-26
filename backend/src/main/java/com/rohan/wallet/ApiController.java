package com.rohan.wallet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    record Credentials(@NotBlank @Email String email, @NotBlank @Size(min = 8, max = 72) String password) {}
    record Token(String token) {}
    record Amount(@NotNull @DecimalMin("1.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal amount) {}
    record Transfer(@NotBlank @Email String toEmail,
                    @NotNull @DecimalMin("1.00") @DecimalMax("100000.00") @Digits(integer = 6, fraction = 2) BigDecimal amount) {}
    record Balance(BigDecimal balance) {}
    record TxView(Long id, String type, BigDecimal amount, Instant createdAt) {}
    record History(List<TxView> items, int page, int totalPages) {}

    private final AuthService auth;
    private final WalletService wallet;

    public ApiController(AuthService auth, WalletService wallet) {
        this.auth = auth;
        this.wallet = wallet;
    }

    @PostMapping("/auth/register")
    Token register(@Valid @RequestBody Credentials c) { return new Token(auth.register(c.email(), c.password())); }

    @PostMapping("/auth/login")
    Token login(@Valid @RequestBody Credentials c) { return new Token(auth.login(c.email(), c.password())); }

    @GetMapping("/wallet")
    Balance balance(@AuthenticationPrincipal Jwt jwt) { return new Balance(wallet.balance(userId(jwt))); }

    @PostMapping("/wallet/top-up")
    TxView topUp(@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String key,
                 @Valid @RequestBody Amount body) {
        var tx = wallet.topUp(userId(jwt), body.amount(), key);
        return view(tx, tx.getToWalletId());
    }

    @PostMapping("/transfers")
    TxView transfer(@AuthenticationPrincipal Jwt jwt, @RequestHeader("Idempotency-Key") @Size(min = 8, max = 64) String key,
                    @Valid @RequestBody Transfer body) {
        Long user = userId(jwt);
        return view(wallet.transfer(user, body.toEmail(), body.amount(), key), wallet.walletId(user));
    }

    @GetMapping("/transactions")
    History history(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page,
                    @RequestParam(defaultValue = "10") int size) {
        Long user = userId(jwt);
        Long own = wallet.walletId(user);
        var result = wallet.history(user, page, size);
        return new History(result.map(t -> view(t, own)).getContent(), result.getNumber(), result.getTotalPages());
    }

    private static Long userId(Jwt jwt) { return Long.valueOf(jwt.getSubject()); }

    private static TxView view(Transaction t, Long ownWalletId) {
        String type = t.getFromWalletId() == null ? "TOP_UP"
                : t.getFromWalletId().equals(ownWalletId) ? "SENT" : "RECEIVED";
        return new TxView(t.getId(), type, t.getAmount(), t.getCreatedAt());
    }
}
