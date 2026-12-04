package mz.com.sgp.services;

import static org.assertj.core.api.Assertions.*;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.EntityManager;
import mz.com.sgp.model.*;
import mz.com.sgp.data.dto.*;
import mz.com.sgp.repository.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;
import mz.com.sgp.config.audit.entity.EntityState;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.hamcrest.Matchers;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class OrderLifecycleTests {
    @org.springframework.beans.factory.annotation.Autowired AuditService auditService;
    @org.springframework.beans.factory.annotation.Autowired ProductServices productServices;
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired OrderLifecycleService service;
    @Autowired StockRepository stocks;
    @Autowired SaleRepository sales;
    @Autowired StockMovementRepository movements;
    ProductEntity product;
    ClientEntity client;
    StockEntity stock;

    @BeforeEach void setup() {
        var category = new CategoryEntity(); category.setName("Marisco"); category.setDescription("Teste"); em.persist(category);
        var species = new SpeciesEntity(); species.setName("Camarão"); species.setDescription("Teste"); species.setCategoryId(category.getId()); em.persist(species);
        var unit = new UnitEntity(); unit.setName("Quilo"); unit.setSymbol("kg-test"); em.persist(unit);
        product = new ProductEntity(); product.setName("Camarão"); product.setDescription("Teste"); product.setCode("test-order");
        product.setPrice(BigDecimal.ONE); product.setSalePrice(new BigDecimal("100.00")); product.setSpeciesId(species.getId()); product.setUnitId(unit.getId()); em.persist(product);
        client = new ClientEntity(); client.setFirstName("Cliente"); client.setPhoneNumber("840000000"); client.setType(ClientType.values()[0]); em.persist(client);
        stock = new StockEntity(); stock.setProductId(product.getId()); stock.setQuantity(new BigDecimal("10")); em.persist(stock);
        // As formas de pagamento vêm da migração V16; nos testes o esquema é gerado, por isso cria-se aqui.
        method("CASH", "Numerário", true, ReferenceMode.NONE);
        method("MPESA", "M-Pesa", false, ReferenceMode.OPTIONAL);
        method("CARD", "Cartão / POS", false, ReferenceMode.OPTIONAL);
        method("TRANSFER", "Transferência", false, ReferenceMode.REQUIRED);
        em.flush();
    }
    PaymentMethodEntity method(String code, String name, boolean change, ReferenceMode reference) {
        var method = new PaymentMethodEntity(); method.setCode(code); method.setName(name);
        method.setRequiresChange(change); method.setReferenceMode(reference); em.persist(method);
        return method;
    }
    @Test
    @WithMockUser(roles = "MANAGER")
    void productWithStockCannotBeDisabledThroughHttp() throws Exception {
        mvc.perform(MockMvcRequestBuilders
                .patch("/api/product/v1/disableProduct/" + product.getId())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(MockMvcResultMatchers.status().isConflict())
            .andExpect(MockMvcResultMatchers.jsonPath("$.detail")
                .value("Não é possível apagar este produto porque ainda tem stock. O saldo deve ser zero."));
        em.clear();
        assertThat(em.find(ProductEntity.class, product.getId()).getStatus())
            .isEqualTo(EntityState.ACTIVE);
        assertThat(em.find(StockEntity.class, stock.getId()).getQuantity()).isEqualByComparingTo("10");
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void productListShowsWhetherProductHasStock() throws Exception {
        var path = "$._embedded.products[?(@.code == 'test-order')].hasStock";
        mvc.perform(MockMvcRequestBuilders.get("/api/product/v1").param("size", "1000"))
            .andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath(path).value(Matchers.contains(true)));
        stock.setQuantity(BigDecimal.ZERO); em.flush();
        mvc.perform(MockMvcRequestBuilders.get("/api/product/v1").param("size", "1000"))
            .andExpect(MockMvcResultMatchers.jsonPath(path).value(Matchers.contains(false)));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void availableProductsIncludeStockQuantity() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/product/v1/findAvailableProducts"))
            .andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$[?(@.code == 'test-order')].stockQuantity").value(Matchers.contains(10.0)));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void historyFiltersByStatusSaleNumberAndDate() throws Exception {
        var pending = create("2");
        var done = create("3");
        service.complete(done.getId(), done.getVersion(), CARD);
        em.flush();
        var today = java.time.LocalDate.now();

        mvc.perform(MockMvcRequestBuilders.get("/api/sale/v1/findAllOrders")
                .param("search", "cliente").param("saleStatus", "ORDERS").param("size", "100"))
            .andExpect(MockMvcResultMatchers.jsonPath("$._embedded.sales[*].id").value(Matchers.hasItem(pending.getId().intValue())))
            .andExpect(MockMvcResultMatchers.jsonPath("$._embedded.sales[*].id").value(Matchers.not(Matchers.hasItem(done.getId().intValue()))));

        mvc.perform(MockMvcRequestBuilders.get("/api/sale/v1/history/summary")
                .param("orders", "true").param("search", "#" + done.getId()))
            .andExpect(MockMvcResultMatchers.jsonPath("$.count").value(1))
            .andExpect(MockMvcResultMatchers.jsonPath("$.completedTotal").value(300.0));

        mvc.perform(MockMvcRequestBuilders.get("/api/sale/v1")
                .param("search", String.valueOf(done.getId())).param("from", today.toString()).param("to", today.toString()))
            .andExpect(MockMvcResultMatchers.jsonPath("$.page.totalElements").value(1));
        mvc.perform(MockMvcRequestBuilders.get("/api/sale/v1")
                .param("search", String.valueOf(done.getId())).param("from", today.plusDays(1).toString()))
            .andExpect(MockMvcResultMatchers.jsonPath("$.page.totalElements").value(0));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    void clientWithPendingOrderCannotBeDisabled() throws Exception {
        var order = create("2");
        mvc.perform(MockMvcRequestBuilders.patch("/api/client/v1/disableClient/" + client.getId()))
            .andExpect(MockMvcResultMatchers.status().isConflict())
            .andExpect(MockMvcResultMatchers.jsonPath("$.detail").value(Matchers.containsString("1 pedido pendente")));
        em.flush(); em.clear();
        assertThat(em.find(ClientEntity.class, client.getId()).getStatus()).isEqualTo(EntityState.ACTIVE);

        mvc.perform(MockMvcRequestBuilders.get("/api/client/v1").param("size", "1000"))
            .andExpect(MockMvcResultMatchers.jsonPath("$._embedded.clients[?(@.id == " + client.getId() + ")].pendingOrders").value(Matchers.contains(1)));

        service.cancel(order.getId(), order.getVersion());
        em.flush();
        mvc.perform(MockMvcRequestBuilders.get("/api/client/v1").param("size", "1000"))
            .andExpect(MockMvcResultMatchers.jsonPath("$._embedded.clients[?(@.id == " + client.getId() + ")].pendingOrders").value(Matchers.contains(0)));
        mvc.perform(MockMvcRequestBuilders.patch("/api/client/v1/disableClient/" + client.getId()))
            .andExpect(MockMvcResultMatchers.status().isOk());
        em.flush(); em.clear();
        assertThat(em.find(ClientEntity.class, client.getId()).getStatus()).isEqualTo(EntityState.INACTIVE);
    }

    static final PaymentDTO CARD = new PaymentDTO("CARD", null, null);
    SaleDTO create(String quantity) {
        var sale = new SaleDTO(); sale.setSaleStatus(SaleStatus.ORDERS); sale.setClientId(client.getId()); sale.setTotalValue(BigDecimal.ONE);
        var line = new SaleItemDTO(); line.setProductId(product.getId()); line.setQuantity(new BigDecimal(quantity)); line.setUnitPrice(BigDecimal.ONE);
        return service.create(sale, List.of(line));
    }
    @Test void registrationDoesNotReserveAndCompletionDeductsOnlyOnce() {
        var order = create("3");
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThat(movements.count()).isZero();
        assertThat(order.getTotalValue()).isEqualByComparingTo("300");
        product.setSalePrice(new BigDecimal("200")); em.flush();
        var detail = service.detail(order.getId());
        assertThat(detail.getItems().get(0).getUnitPrice()).isEqualByComparingTo("100");
        var completed = service.complete(order.getId(), order.getVersion(), CARD);
        assertThat(completed.getSaleStatus()).isEqualTo(SaleStatus.COMPLETED);
        assertThat(stock.getQuantity()).isEqualByComparingTo("7");
        service.complete(order.getId(), order.getVersion(), CARD);
        assertThat(stock.getQuantity()).isEqualByComparingTo("7");
        assertThat(movements.count()).isEqualTo(1);
    }
    SaleDTO sell(String quantity, String method, String reference, String received) {
        var sale = new SaleDTO(); sale.setSaleStatus(SaleStatus.COMPLETED);
        sale.setPaymentMethod(method); sale.setPaymentReference(reference);
        sale.setAmountReceived(received == null ? null : new BigDecimal(received));
        var line = new SaleItemDTO(); line.setProductId(product.getId()); line.setQuantity(new BigDecimal(quantity));
        return service.create(sale, List.of(line));
    }
    @Test void directSaleRecordsPaymentAndChange() {
        var cash = sell("2", "CASH", "ignorada", "500");
        assertThat(cash.getTotalValue()).isEqualByComparingTo("200");
        assertThat(cash.getAmountReceived()).isEqualByComparingTo("500");
        assertThat(cash.getChangeGiven()).isEqualByComparingTo("300");
        assertThat(cash.getPaymentReference()).isNull();
        var mpesa = sell("1", "MPESA", "  QWE123  ", "999");
        assertThat(mpesa.getPaymentMethod()).isEqualTo("MPESA");
        assertThat(mpesa.getPaymentReference()).isEqualTo("QWE123");
        assertThat(mpesa.getAmountReceived()).isNull();
        assertThat(mpesa.getChangeGiven()).isNull();
        assertThat(stock.getQuantity()).isEqualByComparingTo("7");
    }
    @Test void directSaleWithoutValidPaymentMovesNothing() {
        assertThatThrownBy(() -> sell("1", null, null, null)).hasMessageContaining("forma de pagamento");
        assertThatThrownBy(() -> sell("2", "CASH", null, null)).hasMessageContaining("valor entregue");
        assertThatThrownBy(() -> sell("2", "CASH", null, "199.99")).hasMessageContaining("menor que o total");
        assertThatThrownBy(() -> sell("2", "CASH", null, "200.001")).hasMessageContaining("2 casas decimais");
        assertThatThrownBy(() -> sell("1", "TRANSFER", "x".repeat(61), null)).hasMessageContaining("60 caracteres");
        assertThatThrownBy(() -> sell("1", "TRANSFER", "  ", null)).hasMessageContaining("referência do pagamento por Transferência");
        assertThatThrownBy(() -> sell("1", "BITCOIN", null, null)).hasMessageContaining("inválida ou desativada");
        var mpesa = em.createQuery("select m from PaymentMethodEntity m where m.code='MPESA'", PaymentMethodEntity.class).getSingleResult();
        mpesa.setStatus(mz.com.sgp.config.audit.entity.EntityState.INACTIVE); em.flush();
        assertThatThrownBy(() -> sell("1", "MPESA", null, null)).hasMessageContaining("inválida ou desativada");
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThat(movements.count()).isZero();
    }
    @Test void completingOrderRequiresPayment() {
        var order = create("3");
        assertThatThrownBy(() -> service.complete(order.getId(), order.getVersion(), null)).hasMessageContaining("forma de pagamento");
        assertThatThrownBy(() -> service.complete(order.getId(), order.getVersion(), new PaymentDTO("CASH", null, new BigDecimal("299"))))
            .hasMessageContaining("menor que o total");
        assertThat(sales.findById(order.getId()).orElseThrow().getSaleStatus()).isEqualTo(SaleStatus.ORDERS);
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        var done = service.complete(order.getId(), order.getVersion(), new PaymentDTO("CASH", null, new BigDecimal("300")));
        assertThat(done.getChangeGiven()).isEqualByComparingTo("0");
        assertThat(stock.getQuantity()).isEqualByComparingTo("7");
    }
    @Test void saleLinesKeepTheCostOfWhenTheyWereSoldOrDelivered() {
        var sale = sell("2", "CARD", null, null);
        product.setPrice(new BigDecimal("40")); em.flush();
        var order = create("1");
        assertThat(service.detail(order.getId()).getItems().get(0).getUnitCost()).isEqualByComparingTo("40");
        // O preço de compra muda antes da entrega: a margem do pedido usa o custo da conclusão.
        product.setPrice(new BigDecimal("55")); em.flush();
        service.complete(order.getId(), order.getVersion(), CARD);
        em.flush(); em.clear();
        var cost = (BigDecimal) em.createQuery("select i.unitCost from SaleItemEntity i where i.saleId = :id").setParameter("id", order.getId()).getSingleResult();
        assertThat(cost).isEqualByComparingTo("55");
        var saleCost = (BigDecimal) em.createQuery("select i.unitCost from SaleItemEntity i where i.saleId = :id").setParameter("id", sale.getId()).getSingleResult();
        assertThat(saleCost).isEqualByComparingTo("1");
    }
    SaleDTO discounted(String quantity, String type, String value, String reason, String received, String role) {
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("ngoca", null,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority(role))));
        try {
            var sale = new SaleDTO(); sale.setSaleStatus(SaleStatus.COMPLETED); sale.setPaymentMethod("CASH");
            sale.setAmountReceived(new BigDecimal(received));
            sale.setDiscountType(type); sale.setDiscountValue(value == null ? null : new BigDecimal(value)); sale.setDiscountReason(reason);
            var line = new SaleItemDTO(); line.setProductId(product.getId()); line.setQuantity(new BigDecimal(quantity));
            return service.create(sale, List.of(line));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
    @Test void managerDiscountReducesTotalChangeAndIsLogged() {
        // 2 kg a 100 = 200; 10% de desconto deixa 180, e com 200 entregues o troco é 20.
        var sale = discounted("2", "PERCENT", "10", "  Cliente habitual ", "200", "ROLE_MANAGER");
        assertThat(sale.getSubtotalValue()).isEqualByComparingTo("200");
        assertThat(sale.getDiscountAmount()).isEqualByComparingTo("20");
        assertThat(sale.getTotalValue()).isEqualByComparingTo("180");
        assertThat(sale.getChangeGiven()).isEqualByComparingTo("20");
        assertThat(sale.getDiscountReason()).isEqualTo("Cliente habitual");
        assertThat(auditService.forEntity("SALE", sale.getId()).get(0).summary())
            .isEqualTo("Venda #" + sale.getId() + ": desconto de 20,00 MT sobre 200,00 MT · Cliente habitual");
        var amount = discounted("1", "AMOUNT", "15.5", "Produto com defeito", "100", "ROLE_MANAGER");
        assertThat(amount.getTotalValue()).isEqualByComparingTo("84.50");
    }
    @Test void discountsAreLimitedAndOnlyForManagers() {
        assertThatThrownBy(() -> discounted("2", "PERCENT", "10", "Cliente habitual", "200", "ROLE_USER")).hasMessageContaining("Só o Gerente");
        assertThatThrownBy(() -> discounted("2", "PERCENT", "21", "Cliente habitual", "200", "ROLE_MANAGER")).hasMessageContaining("20%");
        assertThatThrownBy(() -> discounted("2", "AMOUNT", "40.01", "Cliente habitual", "200", "ROLE_MANAGER")).hasMessageContaining("20%");
        assertThatThrownBy(() -> discounted("2", "PERCENT", "10", "  ", "200", "ROLE_MANAGER")).hasMessageContaining("motivo");
        assertThatThrownBy(() -> discounted("2", "PERCENT", "0", "Cliente habitual", "200", "ROLE_MANAGER")).hasMessageContaining("maior que zero");
        assertThatThrownBy(() -> discounted("2", "OUTRO", "5", "Cliente habitual", "200", "ROLE_MANAGER")).hasMessageContaining("Tipo de desconto");
        // Com desconto de 10% o total é 180: 179 entregues não chega.
        assertThatThrownBy(() -> discounted("2", "PERCENT", "10", "Cliente habitual", "179", "ROLE_MANAGER")).hasMessageContaining("menor que o total");
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        var order = new SaleDTO(); order.setSaleStatus(SaleStatus.ORDERS); order.setClientId(client.getId());
        order.setDiscountType("PERCENT"); order.setDiscountValue(BigDecimal.TEN); order.setDiscountReason("Teste");
        var line = new SaleItemDTO(); line.setProductId(product.getId()); line.setQuantity(BigDecimal.ONE);
        assertThatThrownBy(() -> service.create(order, List.of(line))).hasMessageContaining("só a vendas diretas");
    }
    @Test void insufficientStockLeavesOrderPending() {
        var order = create("20");
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThatThrownBy(() -> service.complete(order.getId(), order.getVersion(), CARD)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("Stock insuficiente");
        assertThat(sales.findById(order.getId()).orElseThrow().getSaleStatus()).isEqualTo(SaleStatus.ORDERS);
        assertThat(movements.count()).isZero();
    }
    @Test void completingAndCancellingOrdersIsLoggedWithWhoDidIt() {
        var done = create("1");
        var canceled = create("2");
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(
            new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                org.springframework.security.core.userdetails.User.withUsername("ngoca").password("x").roles("MANAGER").build(), null, java.util.List.of()));
        try {
            service.complete(done.getId(), done.getVersion(), new PaymentDTO("MPESA", null, null));
            service.cancel(canceled.getId(), canceled.getVersion());
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        var completedLog = auditService.forEntity("SALE", done.getId());
        assertThat(completedLog).hasSize(1);
        assertThat(completedLog.get(0).summary()).isEqualTo("Pedido #" + done.getId() + " concluído · 100,00 MT · M-Pesa");
        assertThat(completedLog.get(0).user()).isEqualTo("ngoca");
        assertThat(auditService.forEntity("SALE", canceled.getId()).get(0).actionLabel()).isEqualTo("Pedido cancelado");
    }
    @Test void priceChangesKeepAHistory() {
        var dto = productServices.findById(product.getId());
        dto.setSalePrice(new BigDecimal("120")); dto.setPrice(BigDecimal.ONE);
        productServices.update(dto);
        dto.setName("Camarão");
        productServices.update(dto);
        var history = auditService.forEntity("PRODUCT", product.getId());
        assertThat(history).hasSize(1);
        assertThat(history.get(0).summary()).endsWith(": venda 100,00 MT → 120,00 MT");
    }
    @Test void cancellationDoesNotChangeStockAndCannotBeCompleted() {
        var order = create("2");
        service.cancel(order.getId(), order.getVersion());
        service.cancel(order.getId(), order.getVersion());
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThat(movements.count()).isZero();
        assertThatThrownBy(() -> service.complete(order.getId(), order.getVersion(), CARD)).isInstanceOf(ResponseStatusException.class);
    }
    @Test void editingKeepsAgreedPriceAndRejectsStaleVersion() {
        var order = create("2"); var request = service.detail(order.getId());
        product.setSalePrice(new BigDecimal("200"));
        request.getItems().get(0).setQuantity(new BigDecimal("3"));
        var updated = service.update(order.getId(), request);
        assertThat(updated.getTotalValue()).isEqualByComparingTo("300");
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThatThrownBy(() -> service.update(order.getId(), request)).isInstanceOf(ResponseStatusException.class).hasMessageContaining("alterado");
    }
    @Test void clientIsMandatoryForOrders() {
        var request = new SaleDTO(); request.setSaleStatus(SaleStatus.ORDERS);
        assertThatThrownBy(() -> service.create(request, List.of())).isInstanceOf(ResponseStatusException.class).hasMessageContaining("cliente");
    }
    @Test void legacyCancellationReturnsPreviouslyDeductedStockOnlyOnce() {
        var order = create("2");
        sales.findById(order.getId()).orElseThrow().setStockDeducted(true); stock.setQuantity(new BigDecimal("8")); em.flush();
        var version = sales.findById(order.getId()).orElseThrow().getVersion();
        service.cancel(order.getId(), version); service.cancel(order.getId(), version);
        assertThat(stock.getQuantity()).isEqualByComparingTo("10");
        assertThat(movements.count()).isEqualTo(1);
    }
    @Test void httpCompletionReturnsReadableStockConflict() throws Exception {
        var order = create("20");
        mvc.perform(MockMvcRequestBuilders.post("/api/sale/v1/orders/" + order.getId() + "/complete")
            .with(SecurityMockMvcRequestPostProcessors.user("seller").roles("USER"))
            .contentType("application/json").content("{\"version\":" + order.getVersion() + ",\"paymentMethod\":\"MPESA\"}"))
            .andExpect(MockMvcResultMatchers.status().isConflict())
            .andExpect(MockMvcResultMatchers.jsonPath("$.detail").value(Matchers.containsString("Stock insuficiente")));
    }

    @Autowired StockMovementServices historyService;

    @Test void stockHistoryPaginatesAndKeepsTotalsIndependentOfFilters() throws Exception {
        for (int i = 0; i < 15; i++) {
            var movement = new StockMovementEntity();
            movement.setStockId(stock.getId());
            movement.setType(i < 13 ? MovementType.ENTRY : MovementType.EXIT);
            movement.setQuantity(new BigDecimal("2.500"));
            movement.setDescription("Teste de histórico");
            em.persist(movement);
        }
        em.flush();
        var first = historyService.history(product.getId(), 0, 5, null, null, null);
        var second = historyService.history(product.getId(), 1, 5, null, null, null);
        assertThat(first.items()).hasSize(5);
        assertThat(first.totalElements()).isEqualTo(15);
        assertThat(first.movements()).isEqualTo(15);
        assertThat(first.entries()).isEqualByComparingTo("32.5");
        assertThat(first.exits()).isEqualByComparingTo("5");
        assertThat(first.items().stream().map(StockMovementDTO::getId).toList())
            .doesNotContainAnyElementsOf(second.items().stream().map(StockMovementDTO::getId).toList());
        var exits = historyService.history(product.getId(), 0, 5, MovementType.EXIT, null, null);
        assertThat(exits.totalElements()).isEqualTo(2);
        assertThat(exits.entries()).isEqualByComparingTo("32.5");
        var future = historyService.history(product.getId(), 0, 5, null, java.time.LocalDate.now().plusDays(1), null);
        assertThat(future.items()).isEmpty();
        assertThat(future.movements()).isEqualTo(15);
        mvc.perform(MockMvcRequestBuilders.get(
                "/api/stockMovement/v1/product/" + product.getId() + "/history")
                .with(SecurityMockMvcRequestPostProcessors.user("seller").roles("USER")))
            .andExpect(MockMvcResultMatchers.status().isOk())
            .andExpect(MockMvcResultMatchers.jsonPath("$.totalElements").value(15))
            .andExpect(MockMvcResultMatchers.jsonPath("$.items[0].description").value("Teste de histórico"));
        mvc.perform(MockMvcRequestBuilders.get(
                "/api/stockMovement/v1/product/" + product.getId() + "/history?from=2026-10-02&to=2026-10-01")
                .with(SecurityMockMvcRequestPostProcessors.user("seller").roles("USER")))
            .andExpect(MockMvcResultMatchers.status().isBadRequest());
    }

    @Test void completedOrderRecordsMovementReference() {
        var order = create("1");
        service.complete(order.getId(), order.getVersion(), CARD);
        em.flush();
        var history = historyService.history(product.getId(), 0, 5, null, null, null);
        assertThat(history.items()).hasSize(1);
        assertThat(history.items().get(0).getDescription()).isEqualTo("Pedido #" + order.getId());
    }
}
