package io.github.novitanurmalasari.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class MoneyMovementApiTests extends IntegrationTest {

    @Test
    void topUpIncreasesBalance() throws Exception {
        UUID account = openAccount("Ayu", "IDR");

        topUp(account, "150000")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("TOP_UP"))
                .andExpect(jsonPath("$.amount").value(150000.00))
                .andExpect(jsonPath("$.targetAccountId").value(account.toString()));

        assertThat(balanceOf(account)).isEqualByComparingTo("150000.00");
    }

    @Test
    void withdrawalFailsWithoutEnoughBalanceAndChangesNothing() throws Exception {
        UUID account = openAccount("Budi", "IDR");
        topUp(account, "50.00").andExpect(status().isCreated());

        withdraw(account, "50.01")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));

        assertThat(balanceOf(account)).isEqualByComparingTo("50.00");
        withdraw(account, "50.00").andExpect(status().isCreated());
        assertThat(balanceOf(account)).isEqualByComparingTo("0.00");
    }

    @Test
    void transferMovesMoneyAndWritesBothLedgerEntries() throws Exception {
        UUID source = openAccount("Citra", "IDR");
        UUID target = openAccount("Dewi", "IDR");
        topUp(source, "1000.00").andExpect(status().isCreated());

        String transactionId = jsonOf(transfer(source, target, "250.50").andExpect(status().isCreated()))
                .get("id").asText();

        assertThat(balanceOf(source)).isEqualByComparingTo("749.50");
        assertThat(balanceOf(target)).isEqualByComparingTo("250.50");

        mvc.perform(get("/api/v1/transactions/{id}", transactionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.sourceAccountId").value(source.toString()));

        mvc.perform(get("/api/v1/accounts/{id}/statement", source))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].type").value("TRANSFER"))
                .andExpect(jsonPath("$.content[0].amount").value(-250.50))
                .andExpect(jsonPath("$.content[0].balanceAfter").value(749.50))
                .andExpect(jsonPath("$.content[1].type").value("TOP_UP"));

        mvc.perform(get("/api/v1/accounts/{id}/statement", target))
                .andExpect(jsonPath("$.content[0].amount").value(250.50));
    }

    @Test
    void transferBetweenDifferentCurrenciesIsRejected() throws Exception {
        UUID rupiah = openAccount("Eka", "IDR");
        UUID dollar = openAccount("Fajar", "USD");
        topUp(rupiah, "100.00").andExpect(status().isCreated());

        transfer(rupiah, dollar, "10.00")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CURRENCY_MISMATCH"));
        assertThat(balanceOf(rupiah)).isEqualByComparingTo("100.00");
    }

    @Test
    void transferToTheSameAccountIsRejected() throws Exception {
        UUID account = openAccount("Gita", "IDR");
        transfer(account, account, "1.00")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("SAME_ACCOUNT_TRANSFER"));
    }

    @Test
    void rejectsZeroNegativeAndOverPreciseAmounts() throws Exception {
        UUID account = openAccount("Hadi", "IDR");
        for (String amount : new String[] {"0", "-5.00", "1.005"}) {
            topUp(account, amount)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.amount").exists());
        }
        assertThat(balanceOf(account)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void transferFromUnknownAccountReturnsNotFound() throws Exception {
        UUID target = openAccount("Indah", "IDR");
        transfer(UUID.randomUUID(), target, "1.00")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }
}
