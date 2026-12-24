package io.github.novitanurmalasari.wallet.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OpenApiConfig {

    @Bean
    OpenAPI walletOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Wallet Service API")
                .version("1.0.0")
                .description("""
                        Accounts, top-ups, withdrawals and transfers backed by a double-entry ledger.
                        Every request that moves money needs an `Idempotency-Key` header: \
                        sending the same request again returns the original result \
                        instead of moving the money twice.""")
                .license(new License().name("MIT")));
    }
}
