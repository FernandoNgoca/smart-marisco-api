package mz.com.sgp.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import mz.com.sgp.services.AuditService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditAccessTests {
    @Autowired MockMvc mvc;
    @MockBean AuditService audit;

    @Test void onlyAdministratorsAndManagersReadAndNobodyWrites() throws Exception {
        for (String role : new String[]{"ADMIN", "MANAGER"})
            mvc.perform(get("/api/audit/v1").with(user("tester").roles(role))).andExpect(status().isOk());
        mvc.perform(get("/api/audit/v1").with(user("tester").roles("USER"))).andExpect(status().isForbidden());
        for (var request : new org.springframework.test.web.servlet.RequestBuilder[]{
                post("/api/audit/v1").with(user("admin").roles("ADMIN")).contentType("application/json").content("{}"),
                delete("/api/audit/v1/1").with(user("admin").roles("ADMIN")),
                put("/api/audit/v1/1").with(user("admin").roles("ADMIN")).contentType("application/json").content("{}")})
            mvc.perform(request).andExpect(status().isForbidden());
    }
}
