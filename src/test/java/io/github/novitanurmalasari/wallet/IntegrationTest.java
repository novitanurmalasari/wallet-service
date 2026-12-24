package io.github.novitanurmalasari.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected UUID openAccount(String owner, String currency) throws Exception {
        String body = mvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerName", owner, "currency", currency))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(body).get("id").asText());
    }

    protected ResultActions topUp(UUID accountId, String amount, String idempotencyKey) throws Exception {
        return mvc.perform(post("/api/v1/accounts/{id}/top-ups", accountId)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("amount", new BigDecimal(amount)))));
    }

    protected ResultActions topUp(UUID accountId, String amount) throws Exception {
        return topUp(accountId, amount, UUID.randomUUID().toString());
    }

    protected ResultActions withdraw(UUID accountId, String amount) throws Exception {
        return mvc.perform(post("/api/v1/accounts/{id}/withdrawals", accountId)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("amount", new BigDecimal(amount)))));
    }

    protected ResultActions transfer(UUID source, UUID target, String amount, String idempotencyKey)
            throws Exception {
        return mvc.perform(post("/api/v1/transfers")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("sourceAccountId", source, "targetAccountId", target,
                        "amount", new BigDecimal(amount)))));
    }

    protected ResultActions transfer(UUID source, UUID target, String amount) throws Exception {
        return transfer(source, target, amount, UUID.randomUUID().toString());
    }

    protected BigDecimal balanceOf(UUID accountId) throws Exception {
        String body = mvc.perform(get("/api/v1/accounts/{id}", accountId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("balance").decimalValue();
    }

    protected JsonNode jsonOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
