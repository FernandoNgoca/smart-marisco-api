package mz.com.sgp.services;

import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.config.audit.AuditorAwareImpl;
import mz.com.sgp.model.AuditAction;
import static org.junit.jupiter.api.Assertions.*;

class AuditServiceTests {
    private AuditService service(String user) {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE AUDIT_LOG(ID BIGINT AUTO_INCREMENT PRIMARY KEY, CREATED_DATE TIMESTAMP NOT NULL, USERNAME VARCHAR(20), ACTION VARCHAR(40) NOT NULL,"
            + " ENTITY_TYPE VARCHAR(30) NOT NULL, ENTITY_ID BIGINT, SUMMARY VARCHAR(255) NOT NULL)");
        var auditor = mock(AuditorAwareImpl.class);
        when(auditor.getCurrentAuditor()).thenReturn(Optional.ofNullable(user));
        return new AuditService(jdbc, auditor);
    }

    @Test void recordsWhoDidWhatAndFiltersNewestFirst() {
        var service = service("ngoca");
        service.record(AuditAction.ORDER_CANCELED, "SALE", 10L, "Pedido #10 cancelado · 222,00 MT");
        service.record(AuditAction.PRODUCT_PRICE, "PRODUCT", 1L, "Camarão: venda 600,00 MT → 650,00 MT");
        var page = service.search(LocalDate.now(), LocalDate.now(), "", "", 0, 20);
        assertEquals(2, page.totalElements());
        var newest = page.items().get(0);
        assertEquals("PRODUCT_PRICE", newest.action());
        assertEquals("Preço alterado", newest.actionLabel());
        assertEquals("ngoca", newest.user());
        assertEquals(1, service.search(null, null, "ngoca", "ORDER_CANCELED", 0, 20).totalElements());
        assertEquals(0, service.search(null, null, "outro", "", 0, 20).totalElements());
        assertEquals(0, service.search(LocalDate.now().minusDays(3), LocalDate.now().minusDays(1), "", "", 0, 20).totalElements());
        assertEquals(1, service.forEntity("PRODUCT", 1L).size());
        assertTrue(service.forEntity("PRODUCT", 2L).isEmpty());
    }

    @Test void rejectsUnknownActionsAndBadRanges() {
        var service = service("ngoca");
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.search(null, null, "", "APAGAR_TUDO", 0, 20)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.search(LocalDate.now(), LocalDate.now().minusDays(1), "", "", 0, 20)).getStatusCode().value());
        assertEquals(400, assertThrows(ResponseStatusException.class, () -> service.search(null, null, "", "", 0, 500)).getStatusCode().value());
    }

    @Test void formatsAmountsLikeTheApp() {
        assertEquals("1 234,50 MT", AuditService.money(new BigDecimal("1234.5")));
        assertEquals("199 476,5", AuditService.quantity(new BigDecimal("199476.500")));
    }
}
