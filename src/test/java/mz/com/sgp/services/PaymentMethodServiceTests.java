package mz.com.sgp.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import mz.com.sgp.model.ReferenceMode;
import mz.com.sgp.services.PaymentMethodService.Request;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PaymentMethodServiceTests {
    @Autowired PaymentMethodService service;

    @Test void createsWithAFixedCodeAndKeepsItWhenRenamed() {
        var created = service.create(new Request("  Cartão / POS ", null, null, null, null));
        assertThat(created.code()).isEqualTo("CARTAO_POS");
        assertThat(created.referenceMode()).isEqualTo(ReferenceMode.OPTIONAL);
        assertThat(created.active()).isTrue();
        var renamed = service.update(created.id(), new Request("POS BCI", null, ReferenceMode.REQUIRED, 7, null));
        assertThat(renamed.code()).isEqualTo("CARTAO_POS");
        assertThat(renamed.name()).isEqualTo("POS BCI");
        assertThat(renamed.sortOrder()).isEqualTo(7);
        assertThat(service.create(new Request("Cartão POS", null, null, null, null)).code()).isEqualTo("CARTAO_POS_2");
    }

    @Test void changeMeansCashSoNoReferenceIsAsked() {
        var cash = service.create(new Request("Dinheiro", true, ReferenceMode.REQUIRED, null, null));
        assertThat(cash.requiresChange()).isTrue();
        assertThat(cash.referenceMode()).isEqualTo(ReferenceMode.NONE);
    }

    @Test void rejectsDuplicatesBadNamesAndRemovingTheLastActiveMethod() {
        var only = service.create(new Request("mKesh", false, null, null, null));
        assertThatThrownBy(() -> service.create(new Request("MKESH", null, null, null, null))).hasMessageContaining("Já existe");
        assertThatThrownBy(() -> service.create(new Request("x", null, null, null, null))).hasMessageContaining("entre 2 e 60");
        assertThatThrownBy(() -> service.update(only.id(), new Request("mKesh", null, null, -1, null))).hasMessageContaining("ordem");
        // Só esta está ativa no esquema de teste: não pode ser desativada.
        assertThatThrownBy(() -> service.update(only.id(), new Request("mKesh", null, null, null, false))).hasMessageContaining("pelo menos uma");
        var other = service.create(new Request("Cheque", null, null, null, null));
        assertThat(service.update(only.id(), new Request("mKesh", null, null, null, false)).active()).isFalse();
        assertThat(service.list(true)).extracting(PaymentMethodService.View::code).containsExactly(other.code());
        assertThat(service.list(false)).hasSize(2);
        assertThat(service.active("MKESH")).isEmpty();
    }
}
