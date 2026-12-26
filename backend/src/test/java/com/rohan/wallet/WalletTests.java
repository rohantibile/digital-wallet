package com.rohan.wallet;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:wallet;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000}",
        "spring.datasource.username=${TEST_DB_USER:sa}",
        "spring.datasource.password=${TEST_DB_PASSWORD:}",
        "app.jwt-secret=test-only-secret-that-is-32-bytes-long!!"})
@AutoConfigureMockMvc
class WalletTests {
    @Autowired AuthService auth;
    @Autowired WalletService service;
    @Autowired UserRepository users;
    @Autowired MockMvc mvc;

    record Account(Long id, String email) {}

    Account account() {
        String email = UUID.randomUUID() + "@test.com";
        auth.register(email, "password123");
        return new Account(users.findByEmail(email).orElseThrow().getId(), email);
    }

    static BigDecimal rs(String v) { return new BigDecimal(v); }

    String key() { return UUID.randomUUID().toString(); }

    void assertBalance(Account a, String expected) {
        assertEquals(0, service.balance(a.id()).compareTo(rs(expected)));
    }

    @Test
    void transferMovesMoney() {
        Account a = account(), b = account();
        service.topUp(a.id(), rs("500"), key());
        service.transfer(a.id(), b.email(), rs("200"), key());
        assertBalance(a, "300");
        assertBalance(b, "200");
    }

    @Test
    void insufficientBalanceChangesNothing() {
        Account a = account(), b = account();
        assertThrows(ApiException.class, () -> service.transfer(a.id(), b.email(), rs("1"), key()));
        assertBalance(a, "0");
        assertBalance(b, "0");
        assertEquals(0, service.history(a.id(), 0, 10).getTotalElements());
    }

    @Test
    void retryWithSameKeyDebitsOnce() {
        Account a = account(), b = account();
        service.topUp(a.id(), rs("500"), key());
        String k = key();
        var first = service.transfer(a.id(), b.email(), rs("100"), k);
        var retry = service.transfer(a.id(), b.email(), rs("100"), k);
        assertEquals(first.getId(), retry.getId());
        assertBalance(a, "400");
        assertThrows(ApiException.class, () -> service.transfer(a.id(), b.email(), rs("150"), k));
    }

    @Test
    void cannotSendToSelf() {
        Account a = account();
        assertThrows(ApiException.class, () -> service.transfer(a.id(), a.email(), rs("1"), key()));
    }

    @Test
    void concurrentTransfersCannotOverspend() throws Exception {
        Account a = account(), b = account();
        service.topUp(a.id(), rs("100"), key());
        int succeeded = runTogether(10, i -> service.transfer(a.id(), b.email(), rs("80"), key()));
        assertEquals(1, succeeded);
        assertBalance(a, "20");
        assertBalance(b, "80");
    }

    @Test
    void oppositeTransfersDoNotDeadlock() throws Exception {
        Account a = account(), b = account();
        service.topUp(a.id(), rs("1000"), key());
        service.topUp(b.id(), rs("1000"), key());
        int succeeded = runTogether(20, i -> {
            Account from = i % 2 == 0 ? a : b, to = from == a ? b : a;
            service.transfer(from.id(), to.email(), rs("10"), key());
        });
        assertEquals(20, succeeded);
        assertBalance(a, "1000");
        assertBalance(b, "1000");
    }

    @Test
    void walletApiNeedsToken() throws Exception {
        mvc.perform(get("/api/wallet")).andExpect(status().isUnauthorized());
    }

    @Test
    void walletApiAcceptsIssuedToken() throws Exception {
        String token = auth.register(key() + "@test.com", "password123");
        mvc.perform(get("/api/wallet").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.balance").value(0));
    }

    interface Job { void run(int i); }

    int runTogether(int count, Job job) throws Exception {
        var pool = Executors.newFixedThreadPool(count);
        var start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int n = i;
            results.add(pool.submit(() -> {
                start.await();
                try { job.run(n); return true; }
                catch (ApiException expected) { return false; }
            }));
        }
        start.countDown();
        int ok = 0;
        for (var r : results) if (r.get(30, TimeUnit.SECONDS)) ok++;
        pool.shutdown();
        return ok;
    }
}
