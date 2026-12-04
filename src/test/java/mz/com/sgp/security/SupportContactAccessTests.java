package mz.com.sgp.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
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
import mz.com.sgp.services.CompanyService;
import mz.com.sgp.services.SupportContactService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SupportContactAccessTests {
    @Autowired MockMvc mvc;
    @MockBean SupportContactService contacts;
    @MockBean CompanyService company;

    @Test void everyoneReadsButOnlyAdministratorsChangeContacts() throws Exception {
        for (String role : new String[]{"USER", "MANAGER", "ADMIN"})
            mvc.perform(get("/api/settings/v1/support").with(user("tester").roles(role))).andExpect(status().isOk());
        mvc.perform(get("/api/settings/v1/support")).andExpect(status().isUnauthorized());
        String body = "{\"email\":\"a@b.co\",\"whatsapp\":\"258841234567\",\"hours\":\"\"}";
        for (String role : new String[]{"USER", "MANAGER"})
            mvc.perform(put("/api/settings/v1/support").with(user("tester").roles(role)).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/settings/v1/support").with(user("admin").roles("ADMIN")).contentType("application/json").content(body))
            .andExpect(status().isOk());
        verify(contacts, times(1)).update(any(), eq("admin"));
    }

    @Test void companyDataIsPublicToReadAndOnlyAdministratorsChangeIt() throws Exception {
        // O login mostra o nome e o logótipo antes de haver sessão.
        mvc.perform(get("/api/settings/v1/company")).andExpect(status().isOk());
        String body = "{\"name\":\"Mariscos\"}";
        mvc.perform(put("/api/settings/v1/company").contentType("application/json").content(body)).andExpect(status().isUnauthorized());
        for (String role : new String[]{"USER", "MANAGER"})
            mvc.perform(put("/api/settings/v1/company").with(user("tester").roles(role)).contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/settings/v1/company").with(user("admin").roles("ADMIN")).contentType("application/json").content(body))
            .andExpect(status().isOk());
        verify(company, times(1)).update(any(), eq("admin"));
    }
}
