package mz.com.sgp.services;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.services.SupportContactService.SupportContact;
import static org.junit.jupiter.api.Assertions.*;

class SupportContactServiceTests {
    private SupportContactService service() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE APP_SETTING(SETTING_KEY VARCHAR(60) PRIMARY KEY, SETTING_VALUE VARCHAR(255), UPDATED_BY VARCHAR(20), UPDATED_DATE TIMESTAMP)");
        return new SupportContactService(jdbc);
    }

    @Test void startsEmptyAndSavesCleanedContacts() {
        var service = service();
        assertEquals(new SupportContact("", "", ""), service.get());
        var saved = service.update(new SupportContact("  suporte@mariscos.co.mz ", "+258 (84) 123-4567", " Seg–Sex, 8h–17h "), "admin");
        assertEquals(new SupportContact("suporte@mariscos.co.mz", "258841234567", "Seg–Sex, 8h–17h"), saved);
        assertEquals(saved, service.get());
        // Guardar outra vez substitui os valores, incluindo limpar um campo.
        assertEquals(new SupportContact("", "258841234567", ""), service.update(new SupportContact("", "258841234567", null), "admin"));
    }

    @Test void rejectsInvalidContactsWithoutSaving() {
        var service = service();
        for (var request : new SupportContact[]{
                new SupportContact("sem-arroba", "", ""),
                new SupportContact("", "84 123", ""),
                new SupportContact("", "25884123456a", ""),
                new SupportContact("", "", "x".repeat(121))}) {
            var error = assertThrows(ResponseStatusException.class, () -> service.update(request, "admin"));
            assertEquals(400, error.getStatusCode().value());
        }
        assertEquals(new SupportContact("", "", ""), service.get());
    }
}
