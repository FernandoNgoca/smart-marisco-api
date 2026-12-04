package mz.com.sgp.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import mz.com.sgp.services.CompanyService.Company;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CompanyServiceTests {
    @Autowired CompanyService service;

    /** PNG mínimo válido (1×1), para testar o logótipo. */
    static final String PNG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==";

    @Test void startsWithTheOriginalNameAndSavesCleanedData() {
        assertThat(service.get().name()).isEqualTo("Mariscos do Índico");
        assertThat(service.logoPng()).isNull();
        var saved = service.update(new Company("  Mariscos do Índico, Lda ", "400 123 456", " Av. Marginal, 100, Maputo ",
            "+258 84 123 4567", "geral@mariscos.co.mz", "Volte sempre!", PNG), "admin");
        assertThat(saved).isEqualTo(new Company("Mariscos do Índico, Lda", "400123456", "Av. Marginal, 100, Maputo",
            "+258 84 123 4567", "geral@mariscos.co.mz", "Volte sempre!", PNG));
        assertThat(service.get()).isEqualTo(saved);
        assertThat(service.logoPng()).isEqualTo(Base64.getDecoder().decode(PNG.substring("data:image/png;base64,".length())));
        // Limpar o logótipo volta ao original.
        assertThat(service.update(new Company("Mariscos", "", "", "", "", "", ""), "admin").logo()).isEmpty();
        assertThat(service.logoPng()).isNull();
    }

    @Test void rejectsInvalidData() {
        assertThatThrownBy(() -> service.update(new Company(" ", "", "", "", "", "", ""), "admin")).hasMessageContaining("nome da empresa");
        assertThatThrownBy(() -> service.update(new Company("Mariscos", "12345", "", "", "", "", ""), "admin")).hasMessageContaining("NUIT");
        assertThatThrownBy(() -> service.update(new Company("Mariscos", "", "", "84-abc", "", "", ""), "admin")).hasMessageContaining("telefone");
        assertThatThrownBy(() -> service.update(new Company("Mariscos", "", "", "", "sem-arroba", "", ""), "admin")).hasMessageContaining("email");
        assertThatThrownBy(() -> service.update(new Company("Mariscos", "", "", "", "", "", "data:image/jpeg;base64,AAAA"), "admin")).hasMessageContaining("PNG");
        // Diz que é PNG mas o conteúdo não é.
        assertThatThrownBy(() -> service.update(new Company("Mariscos", "", "", "", "", "", "data:image/png;base64,"
            + Base64.getEncoder().encodeToString("não é png".getBytes())), "admin")).hasMessageContaining("PNG");
        assertThat(service.get().name()).isEqualTo("Mariscos do Índico");
    }
}
