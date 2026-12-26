package com.rohan.wallet;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository users;
    private final WalletRepository wallets;
    private final PasswordEncoder encoder;
    private final JwtEncoder jwt;

    public AuthService(UserRepository users, WalletRepository wallets, PasswordEncoder encoder, JwtEncoder jwt) {
        this.users = users;
        this.wallets = wallets;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    @Transactional
    public String register(String email, String password) {
        String normalized = email.trim().toLowerCase();
        if (users.findByEmail(normalized).isPresent()) throw ApiException.conflict("Email already registered");
        User user = users.save(new User(normalized, encoder.encode(password)));
        wallets.save(new Wallet(user.getId()));
        return token(user);
    }

    public String login(String email, String password) {
        return users.findByEmail(email.trim().toLowerCase())
                .filter(u -> encoder.matches(password, u.getPasswordHash()))
                .map(this::token)
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
    }

    private String token(User user) {
        var claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plus(1, ChronoUnit.HOURS))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwt.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
