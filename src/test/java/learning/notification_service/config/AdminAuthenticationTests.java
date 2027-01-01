package learning.notification_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "ADMIN_USERNAME=test-admin",
        "ADMIN_PASSWORD=test-admin-password"
})
@AutoConfigureMockMvc
class AdminAuthenticationTests {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void adminEndpointRejectsRequestsWithoutCredentials() throws Exception {
        mockMvc.perform(get("/admin/dead-letters"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminEndpointAcceptsAdminCredentials() throws Exception {
        String credentials = Base64.getEncoder().encodeToString(
                "test-admin:test-admin-password".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/admin/dead-letters")
                        .header(HttpHeaders.AUTHORIZATION, "Basic " + credentials))
                .andExpect(status().isOk());
    }
}
