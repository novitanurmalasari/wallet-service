package io.github.novitanurmalasari.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class IdempotencyTests extends IntegrationTest {

    @Test
    void retryWithSameKeyReturnsOriginalResultAndMovesMoneyOnce() throws Exception {
        UUID source = openAccount("Joko", "IDR");
        UUID target = openAccount("Kartika", "IDR");
        topUp(source, "100.00").andExpect(status().isCreated());
        String key = UUID.randomUUID().toString();

        String first = transfer(source, target, "40.00", key)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "false"))
                .andReturn().getResponse().getContentAsString();

        String retry = transfer(source, target, "40", key)
                .andExpect(status().isCreated())
                .andExpect(header().string("Idempotent-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(objectMapper.readTree(retry)).isEqualTo(objectMapper.readTree(first));
        assertThat(balanceOf(source)).isEqualByComparingTo("60.00");
        assertThat(balanceOf(target)).isEqualByComparingTo("40.00");
    }

    @Test
    void sameKeyWithDifferentRequestIsRejected() throws Exception {
        UUID account = openAccount("Lestari", "IDR");
        String key = UUID.randomUUID().toString();
        topUp(account, "10.00", key).andExpect(status().isCreated());

        topUp(account, "99.00", key)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(balanceOf(account)).isEqualByComparingTo("10.00");
    }

    @Test
    void sameKeyOnAnotherEndpointIsRejected() throws Exception {
        UUID account = openAccount("Maya", "IDR");
        String key = UUID.randomUUID().toString();
        topUp(account, "10.00", key).andExpect(status().isCreated());

        mvc.perform(post("/api/v1/accounts/{id}/withdrawals", account)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", new BigDecimal("10.00")))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void missingOrInvalidKeyIsRejected() throws Exception {
        UUID account = openAccount("Nadia", "IDR");
        mvc.perform(post("/api/v1/accounts/{id}/top-ups", account)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("amount", new BigDecimal("1.00")))))
                .andExpect(status().isBadRequest());

        topUp(account, "1.00", "x".repeat(101))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
    }

    @Test
    void failedRequestDoesNotConsumeTheKey() throws Exception {
        UUID account = openAccount("Oki", "IDR");
        String key = UUID.randomUUID().toString();

        withdrawWithKey(account, "5.00", key).andExpect(status().isUnprocessableEntity());
        topUp(account, "5.00").andExpect(status().isCreated());
        withdrawWithKey(account, "5.00", key).andExpect(status().isCreated());

        assertThat(balanceOf(account)).isEqualByComparingTo("0.00");
    }

    @Test
    void concurrentRequestsWithSameKeyRunOnce() throws Exception {
        UUID account = openAccount("Putri", "IDR");
        String key = UUID.randomUUID().toString();
        int clients = 10;

        ExecutorService pool = Executors.newFixedThreadPool(clients);
        try {
            List<Callable<Integer>> calls = new ArrayList<>();
            for (int i = 0; i < clients; i++) {
                calls.add(() -> topUp(account, "25.00", key).andReturn().getResponse().getStatus());
            }
            for (Future<Integer> result : pool.invokeAll(calls)) {
                assertThat(result.get()).isEqualTo(201);
            }
        } finally {
            pool.shutdown();
        }

        assertThat(balanceOf(account)).isEqualByComparingTo("25.00");
        mvc.perform(get("/api/v1/accounts/{id}/statement", account))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    private org.springframework.test.web.servlet.ResultActions withdrawWithKey(UUID account, String amount,
            String key) throws Exception {
        return mvc.perform(post("/api/v1/accounts/{id}/withdrawals", account)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("amount", new BigDecimal(amount)))));
    }
}
