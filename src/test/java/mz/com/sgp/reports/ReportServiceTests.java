package mz.com.sgp.reports;

import java.time.LocalDate;
import java.util.zip.ZipInputStream;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class ReportServiceTests {
    private ReportService service() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE CLIENT(ID BIGINT, FIRST_NAME VARCHAR, LAST_NAME VARCHAR)");
        jdbc.execute("CREATE TABLE SALE(ID BIGINT, CLIENT_ID BIGINT, STATUS INT, SALE_STATUS VARCHAR, COMPLETED_DATE TIMESTAMP, CREATED_DATE TIMESTAMP, CREATED_BY VARCHAR, TOTAL_VALUE DECIMAL(12,2), PAYMENT_METHOD VARCHAR, DISCOUNT_AMOUNT DECIMAL(19,2))");
        jdbc.execute("CREATE TABLE UNIT(ID BIGINT, SYMBOL VARCHAR)");
        jdbc.execute("CREATE TABLE PAYMENT_METHOD(CODE VARCHAR, NAME VARCHAR, STATUS INT, SORT_ORDER INT)");
        jdbc.update("INSERT INTO PAYMENT_METHOD VALUES('CASH','Numerário',1,1),('MPESA','M-Pesa',1,2),('EMOLA','e-Mola',1,3),('CARD','Cartão / POS',1,4),('TRANSFER','Transferência',1,5)");
        jdbc.execute("CREATE TABLE PRODUCT(ID BIGINT, UNIT_ID BIGINT, CODE VARCHAR, NAME VARCHAR, STATUS INT, PRICE DECIMAL(12,2), SALE_PRICE DECIMAL(12,2), SPECIES_ID BIGINT, MIN_STOCK DECIMAL(10,3))");
        jdbc.execute("CREATE TABLE SPECIES(ID BIGINT, NAME VARCHAR)");
        jdbc.execute("CREATE TABLE SALE_ITEM(ID BIGINT, SALE_ID BIGINT, PRODUCT_ID BIGINT, STATUS INT, QUANTITY DECIMAL(10,3), UNIT_PRICE DECIMAL(19,2), UNIT_COST DECIMAL(19,2))");
        jdbc.execute("CREATE TABLE STOCK(ID BIGINT, PRODUCT_ID BIGINT, STATUS INT, QUANTITY DECIMAL(10,3))");
        jdbc.execute("CREATE TABLE STOCK_MOVEMENT(ID BIGINT, STOCK_ID BIGINT, STATUS INT, CREATED_DATE TIMESTAMP, MOVEMENT_TYPE VARCHAR, QUANTITY DECIMAL(10,3), DESCRIPTION VARCHAR, CREATED_BY VARCHAR, REASON VARCHAR)");
        jdbc.update("INSERT INTO CLIENT VALUES(1,'=SUM(A1:A9)','<Cliente>')");
        for (int i=1;i<=15;i++) jdbc.update("INSERT INTO SALE VALUES(?,1,1,'COMPLETED','2026-09-30 23:59:59','2026-08-01 12:00:00',?,10,?,NULL)",i,i<=12?"seller":"manager",i<=10?"CASH":i<=14?"MPESA":null);
        jdbc.update("INSERT INTO SALE VALUES(16,NULL,1,'ORDERS',NULL,'2026-09-30 12:00:00','seller',500,NULL,NULL)");
        jdbc.update("INSERT INTO SALE VALUES(17,NULL,1,'COMPLETED','2026-10-01 00:00:00','2026-09-30 12:00:00','seller',500,NULL,NULL)");
        jdbc.update("INSERT INTO SALE VALUES(18,NULL,0,'COMPLETED','2026-09-30 12:00:00','2026-09-30 12:00:00','seller',500,NULL,NULL)");
        jdbc.update("INSERT INTO UNIT VALUES(1,'kg')");
        jdbc.update("INSERT INTO PRODUCT VALUES(1,1,'P001','Camarão',1,400,600,1,NULL),(2,1,'P002','Peixe',1,100,150,2,NULL),(3,1,'P003','Inativo',0,50,80,2,NULL)");
        jdbc.update("INSERT INTO SPECIES VALUES(1,'Tigre'),(2,'Pargo')");
        // Vendas 1–14: 1 kg de camarão a 10 MT com custo 6. Venda 15 (antiga): 2 kg de peixe a 5 MT, sem custo guardado.
        for (int i=1;i<=14;i++) jdbc.update("INSERT INTO SALE_ITEM VALUES(?,?,1,1,1,10,6)",i,i);
        jdbc.update("INSERT INTO SALE_ITEM VALUES(15,15,2,1,2,5,NULL)");
        jdbc.update("INSERT INTO STOCK VALUES(1,1,1,3.500),(2,2,1,0),(3,3,1,2)");
        jdbc.update("INSERT INTO STOCK_MOVEMENT VALUES(1,1,1,'2026-09-30 08:00:00','ENTRY',5,'Entrada manual','seller',NULL),(2,1,1,'2026-09-30 09:00:00','EXIT',1.5,'Venda #1','seller',NULL),"
            + "(3,1,1,'2026-09-30 10:00:00','EXIT',0.25,'Quebra de peso / descongelamento','manager','BREAKAGE'),(4,1,1,'2026-09-30 11:00:00','ENTRY',0.5,'Acerto de contagem','manager','COUNT')");
        return new ReportService(jdbc);
    }
    private ReportService.Report read(ReportService service, String type, String search, String filter, int page) {
        return service.read(type,LocalDate.of(2026,9,1),LocalDate.of(2026,9,30),search,filter,"",page,10,false);
    }
    private void check(boolean condition) { if(!condition) throw new AssertionError(); }
    @Test void salesUseCompletionDateAndFullFilteredTotals() {
        var service=service(); var result=read(service,"sales","","",0);
        check(result.totalElements()==15 && result.rows().size()==10);
        check(result.metrics().get(1).value().intValueExact()==150);
        check(result.metrics().get(2).value().intValueExact()==10);
        check(read(service,"sales","","",1).rows().size()==5);
        check(service.read("sales",LocalDate.of(2026,9,1),LocalDate.of(2026,9,30),"","","other",0,10,false).totalElements()==0);
    }
    @Test void cashCloseTotalsByPaymentMethodAndSeller() {
        var service=service();
        // Vendas 1–10 em numerário, 11–14 por M-Pesa, 15 sem forma registada; 13–15 registadas por "manager".
        var cash=read(service,"cash","","",0);
        check(cash.totalElements()==4);
        var totals=new java.util.HashMap<String,java.math.BigDecimal>();
        cash.metrics().forEach(m->totals.put(m.label(),m.value()));
        check(totals.get("Total faturado").compareTo(new java.math.BigDecimal("150"))==0);
        check(totals.get("Numerário").compareTo(new java.math.BigDecimal("100"))==0);
        check(totals.get("M-Pesa").compareTo(new java.math.BigDecimal("40"))==0);
        check(totals.get("e-Mola").signum()==0);
        check(totals.get("Não registado").compareTo(new java.math.BigDecimal("10"))==0);
        check(cash.rows().get(0).get(0).equals("Numerário") && cash.rows().get(0).get(2).toString().equals("10"));
        check(read(service,"cash","","MPESA",0).metrics().get(0).value().compareTo(new java.math.BigDecimal("40"))==0);
        check(service.read("cash",LocalDate.of(2026,9,1),LocalDate.of(2026,9,30),"","","manager",0,10,false).totalElements()==2);
    }
    @Test void salesShowAndFilterThePaymentMethod() {
        var service=service();
        var sales=read(service,"sales","","",0);
        check(sales.columns().get(4).label().equals("Pagamento"));
        check(read(service,"sales","","CASH",0).totalElements()==10);
        check(read(service,"sales","","NONE",0).totalElements()==1);
        check(read(service,"sales","","NONE",0).period().endsWith("Não registado"));
        try { read(service,"sales","","BITCOIN",0); throw new AssertionError(); } catch (org.springframework.web.server.ResponseStatusException e) { check(e.getStatusCode().value()==400); }
    }
    @Test void salesMarginLeavesOutSalesWithoutCost() {
        var metrics=metrics(read(service(),"sales","","",0));
        check(metrics.get("Margem bruta").compareTo(new java.math.BigDecimal("56.00"))==0);
        check(metrics.get("Margem %").compareTo(new java.math.BigDecimal("40.0"))==0);
        check(metrics.get("Vendas sem custo registado").intValueExact()==1);
        var row=read(service(),"sales","","",1).rows().stream().filter(r->r.get(0).toString().equals("1")).findFirst().orElseThrow();
        check(new java.math.BigDecimal(row.get(7).toString()).compareTo(new java.math.BigDecimal("6"))==0 && new java.math.BigDecimal(row.get(8).toString()).compareTo(new java.math.BigDecimal("4"))==0);
    }
    @Test void productsGroupQuantitiesRevenueAndMargin() {
        var report=read(service(),"products","","",0);
        check(report.totalElements()==2);
        var shrimp=report.rows().get(0);
        check(shrimp.get(1).equals("Camarão") && shrimp.get(2).equals("Tigre") && new java.math.BigDecimal(shrimp.get(3).toString()).compareTo(new java.math.BigDecimal("14"))==0);
        check(shrimp.get(5).toString().equals("14") && new java.math.BigDecimal(shrimp.get(6).toString()).compareTo(new java.math.BigDecimal("140"))==0);
        check(new java.math.BigDecimal(shrimp.get(8).toString()).compareTo(new java.math.BigDecimal("56"))==0);
        check(report.rows().get(1).get(7).equals(""));
        var metrics=metrics(report);
        check(metrics.get("Produtos vendidos").intValueExact()==2 && metrics.get("Faturação").compareTo(new java.math.BigDecimal("150.00"))==0);
        check(metrics.get("Margem bruta").compareTo(new java.math.BigDecimal("56.00"))==0 && metrics.get("Linhas sem custo registado").intValueExact()==1);
        check(read(service(),"products","pargo","",0).totalElements()==1);
    }
    @Test void stockReportValuesAtCostAndSalePrice() {
        var report=read(service(),"stock","","",0);
        var metrics=metrics(report);
        // Só o camarão ativo tem stock: 3,5 kg × 400 = 1400 ao custo e × 600 = 2100 de venda.
        check(metrics.get("Valor ao custo").compareTo(new java.math.BigDecimal("1400.00"))==0);
        check(metrics.get("Valor de venda").compareTo(new java.math.BigDecimal("2100.00"))==0);
        check(report.columns().get(7).label().equals("Valor ao custo (MT)"));
    }
    private java.util.Map<String,java.math.BigDecimal> metrics(ReportService.Report report) {
        var map=new java.util.HashMap<String,java.math.BigDecimal>();
        report.metrics().forEach(m->map.put(m.label(),m.value()));
        return map;
    }
    @Test void lowStockFollowsEachProductMinimum() {
        var service=service();
        check(read(service,"stock","","low",0).totalElements()==1);
        // Com mínimo 3, os 3,5 kg de camarão deixam de ser stock baixo.
        var jdbc=(org.springframework.jdbc.core.JdbcTemplate)org.springframework.test.util.ReflectionTestUtils.getField(service,"jdbc");
        jdbc.update("UPDATE PRODUCT SET MIN_STOCK=3 WHERE ID=1");
        var report=read(service,"stock","","low",0);
        check(report.totalElements()==0);
        var all=read(service,"stock","","",0);
        check(all.rows().get(0).get(4).toString().equals("3.000") && all.rows().get(0).get(5).equals("Disponível"));
    }
    @Test void stockAndMovementsRespectFiltersAndUnits() {
        var service=service();
        check(read(service,"stock","","",0).totalElements()==2);
        check(read(service,"stock","","low",0).totalElements()==1);
        check(read(service,"stock","","empty",0).totalElements()==1);
        check(read(service,"stock","%","",0).totalElements()==0);
        check(read(service,"movements","Camarão","EXIT",0).rows().get(0).get(4).toString().equals("-0.250"));
        var adjustments=read(service,"movements","","ADJUST",0);
        check(adjustments.totalElements()==2);
        check(adjustments.period().endsWith("Quebras e ajustes"));
        // Só a saída por quebra conta como perda: 0,25 kg × 400 MT. O acerto para cima não.
        var losses=adjustments.metrics().stream().filter(m->m.label().startsWith("Perdas")).findFirst().orElseThrow();
        check(losses.value().compareTo(new java.math.BigDecimal("100.00"))==0);
    }
    @Test void workbookStoresTextWithoutExecutingFormulas() throws Exception {
        var result=read(service(),"sales","","",0);
        try(var zip=new ZipInputStream(new ByteArrayInputStream(ReportWorkbook.write(result)))) {
            String sheet="";var names=new java.util.HashSet<String>();
            for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry()) { names.add(entry.getName());if(entry.getName().endsWith("sheet1.xml")) sheet=new String(zip.readAllBytes(),StandardCharsets.UTF_8); }
            check(names.contains("xl/media/logo.png"));check(names.contains("xl/styles.xml"));check(sheet.contains("<drawing r:id=\"rId1\"/>"));check(sheet.contains("=SUM(A1:A9) &lt;Cliente&gt;"));check(!sheet.contains("<f>"));check(sheet.contains("<v>150.00</v>"));
        }
    }
    @Test void reportAuthorizationOnlyAllowsNonAdministrativeManagers() {
        String rule = ReportController.class.getAnnotation(org.springframework.security.access.prepost.PreAuthorize.class).value();
        var expression = new org.springframework.expression.spel.standard.SpelExpressionParser().parseExpression(rule);
        for (String[] roles : new String[][]{{"ROLE_MANAGER"}, {"ROLE_USER"}, {"ROLE_ADMIN"}, {"ROLE_ADMIN", "ROLE_MANAGER"}}) {
            var auth = new org.springframework.security.authentication.TestingAuthenticationToken("user", "", roles);
            var root = new org.springframework.security.access.expression.SecurityExpressionRoot(auth) {};
            boolean allowed = Boolean.TRUE.equals(expression.getValue(new org.springframework.expression.spel.support.StandardEvaluationContext(root), Boolean.class));
            check(allowed == (roles.length == 1 && roles[0].equals("ROLE_MANAGER")));
        }
    }
    public static void main(String[] args) throws Exception {
        var tests=new ReportServiceTests(); tests.salesUseCompletionDateAndFullFilteredTotals(); tests.stockAndMovementsRespectFiltersAndUnits(); tests.workbookStoresTextWithoutExecutingFormulas(); tests.reportAuthorizationOnlyAllowsNonAdministrativeManagers();
        System.out.println("Report checks passed: completion dates, totals, pagination, stock filters, literal search, units, XLSX escaping.");
    }
}
