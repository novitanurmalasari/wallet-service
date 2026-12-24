package io.github.novitanurmalasari.wallet;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class DemoPageTests extends IntegrationTest {

    @Test
    void rootOpensTheDemoPage() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(forwardedUrl("index.html"));
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Wallet Service")));
    }

    @Test
    void demoScriptCallsTheVersionedApi() throws Exception {
        mvc.perform(get("/demo.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("const API = 'api/v1'")));
    }
}
