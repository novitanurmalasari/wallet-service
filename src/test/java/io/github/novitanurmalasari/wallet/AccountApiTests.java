package io.github.novitanurmalasari.wallet;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AccountApiTests extends IntegrationTest {

    @Test
    void opensAccountWithZeroBalance() throws Exception {
        mvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerName", "  Novita  ", "currency", "IDR"))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.startsWith("/api/v1/accounts/")))
                .andExpect(jsonPath("$.ownerName").value("Novita"))
                .andExpect(jsonPath("$.currency").value("IDR"))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void rejectsInvalidAccountRequest() throws Exception {
        mvc.perform(post("/api/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerName", " ", "currency", "rupiah"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.ownerName").exists())
                .andExpect(jsonPath("$.errors.currency").exists());
    }

    @Test
    void returnsProblemDetailForUnknownAccount() throws Exception {
        mvc.perform(get("/api/v1/accounts/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void frozenAccountCannotMoveMoney() throws Exception {
        UUID account = openAccount("Frozen", "IDR");
        topUp(account, "100.00").andExpect(status().isCreated());

        mvc.perform(patch("/api/v1/accounts/{id}/status", account)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "FROZEN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FROZEN"));

        topUp(account, "10.00").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVE"));
        withdraw(account, "10.00").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsInvalidStatementPaging() throws Exception {
        UUID account = openAccount("Paging", "IDR");
        mvc.perform(get("/api/v1/accounts/{id}/statement", account).param("size", "500"))
                .andExpect(status().isBadRequest());
    }
}
