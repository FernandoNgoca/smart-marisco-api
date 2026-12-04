package mz.com.sgp.reports;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
@Transactional(readOnly = true)
public class ReportService {
    private final JdbcTemplate jdbc;
    public ReportService(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Column(String label, String kind) {}
    public record Metric(String label, BigDecimal value, String kind) {}
    public record Report(String title, String period, String generatedAt, List<Column> columns,
        List<List<Object>> rows, long totalElements, List<Metric> metrics) {}
    record Query(String title, String select, String from, String order, List<Column> columns, List<Object> args) {}
    private Column col(String label, String kind) { return new Column(label, kind); }
    private static final String NO_PAYMENT = "Não registado";
    /** Nome da forma de pagamento em SQL, a partir do enum, para o relatório e a exportação mostrarem o mesmo texto. */
    private static final String PAYMENT_LABEL = "CASE s.PAYMENT_METHOD "
        + java.util.Arrays.stream(mz.com.sgp.model.PaymentMethod.values()).map(m -> "WHEN '" + m.name() + "' THEN '" + m.label() + "' ").reduce("", String::concat)
        + "ELSE '" + NO_PAYMENT + "' END";
    /** Filtro por forma de pagamento; NONE são as vendas sem forma registada (anteriores a este registo). */
    private String paymentFilter(String filter, List<Object> args) {
        if (filter.isEmpty()) return "";
        if (filter.equals("NONE")) return " AND s.PAYMENT_METHOD IS NULL";
        try { mz.com.sgp.model.PaymentMethod.valueOf(filter); } catch (IllegalArgumentException e) { throw bad("Forma de pagamento inválida"); }
        args.add(filter);
        return " AND s.PAYMENT_METHOD=?";
    }
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }

    public Report read(String type, LocalDate from, LocalDate to, String search, String filter, String seller, int page, int size, boolean export) {
        if (page < 0 || size < 1 || size > (export ? 10000 : 100)) throw bad("Paginação inválida");
        if (from == null) from = LocalDate.now().withDayOfMonth(1);
        if (to == null) to = LocalDate.now();
        if (from.isAfter(to) || to.getYear() > 9998) throw bad("Período inválido");
        search = search == null ? "" : search.trim();
        seller = seller == null ? "" : seller.trim();
        filter = filter == null ? "" : filter;
        if (search.length() > 100 || seller.length() > 100) throw bad("Filtro demasiado longo");
        List<Object> args = new ArrayList<>();
        String where;
        Query q;
        String like = "%" + search.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        switch (type) {
            case "sales" -> {
                where = " FROM SALE s LEFT JOIN CLIENT c ON c.ID=s.CLIENT_ID WHERE s.STATUS=1 AND s.SALE_STATUS='COMPLETED' AND COALESCE(s.COMPLETED_DATE,s.CREATED_DATE)>=? AND COALESCE(s.COMPLETED_DATE,s.CREATED_DATE)<?";
                args.add(from.atStartOfDay()); args.add(to.plusDays(1).atStartOfDay());
                if (!seller.isEmpty()) { where += " AND s.CREATED_BY=?"; args.add(seller); }
                where += paymentFilter(filter, args);
                q = new Query("Vendas", "s.ID, COALESCE(s.COMPLETED_DATE,s.CREATED_DATE), COALESCE(CONCAT(c.FIRST_NAME, ' ', COALESCE(c.LAST_NAME,'')), 'Consumidor final'), COALESCE(s.CREATED_BY,'Não registado'), " + PAYMENT_LABEL + ", s.TOTAL_VALUE", where,
                    "COALESCE(s.COMPLETED_DATE,s.CREATED_DATE) DESC, s.ID DESC", List.of(col("Venda", "text"), col("Data de conclusão", "date"), col("Cliente", "text"), col("Registado por", "text"), col("Pagamento", "text"), col("Total (MT)", "money")), args);
            }
            case "cash" -> {
                // Fecho de caixa: vendas concluídas no período por forma de pagamento e por quem as registou.
                where = " FROM SALE s WHERE s.STATUS=1 AND s.SALE_STATUS='COMPLETED' AND COALESCE(s.COMPLETED_DATE,s.CREATED_DATE)>=? AND COALESCE(s.COMPLETED_DATE,s.CREATED_DATE)<?";
                args.add(from.atStartOfDay()); args.add(to.plusDays(1).atStartOfDay());
                if (!seller.isEmpty()) { where += " AND s.CREATED_BY=?"; args.add(seller); }
                where += paymentFilter(filter, args);
                q = new Query("Fecho de caixa", PAYMENT_LABEL + ", COALESCE(s.CREATED_BY,'Não registado'), COUNT(*), SUM(s.TOTAL_VALUE)",
                    where + " GROUP BY s.PAYMENT_METHOD, s.CREATED_BY", "SUM(s.TOTAL_VALUE) DESC, s.PAYMENT_METHOD, s.CREATED_BY",
                    List.of(col("Forma de pagamento", "text"), col("Registado por", "text"), col("Vendas", "number"), col("Total (MT)", "money")), args);
            }
            case "stock" -> {
                where = " FROM STOCK s JOIN PRODUCT p ON p.ID=s.PRODUCT_ID LEFT JOIN UNIT u ON u.ID=p.UNIT_ID WHERE s.STATUS=1 AND p.STATUS=1";
                if (!search.isEmpty()) { where += " AND (LOWER(p.NAME) LIKE ? ESCAPE '!' OR LOWER(p.CODE) LIKE ? ESCAPE '!')"; args.add(like); args.add(like); }
                if (filter.equals("low")) where += " AND s.QUANTITY>0 AND s.QUANTITY<=5";
                else if (filter.equals("empty")) where += " AND s.QUANTITY<=0";
                else if (!filter.isEmpty()) throw bad("Estado de stock inválido");
                q = new Query("Stock atual", "p.CODE, p.NAME, s.QUANTITY, COALESCE(u.SYMBOL,''), CASE WHEN s.QUANTITY<=0 THEN 'Esgotado' WHEN s.QUANTITY<=5 THEN 'Stock baixo' ELSE 'Disponível' END", where, "p.NAME, s.ID", List.of(col("Código", "text"), col("Produto", "text"), col("Quantidade", "number"), col("Unidade", "text"), col("Estado", "text")), args);
            }
            case "movements" -> {
                where = " FROM STOCK_MOVEMENT m JOIN STOCK s ON s.ID=m.STOCK_ID JOIN PRODUCT p ON p.ID=s.PRODUCT_ID LEFT JOIN UNIT u ON u.ID=p.UNIT_ID WHERE m.STATUS=1 AND m.CREATED_DATE>=? AND m.CREATED_DATE<?";
                args.add(from.atStartOfDay()); args.add(to.plusDays(1).atStartOfDay());
                if (!search.isEmpty()) { where += " AND (LOWER(p.NAME) LIKE ? ESCAPE '!' OR LOWER(p.CODE) LIKE ? ESCAPE '!')"; args.add(like); args.add(like); }
                if (filter.equals("ENTRY") || filter.equals("EXIT")) { where += " AND m.MOVEMENT_TYPE=?"; args.add(filter); }
                else if (filter.equals("ADJUST")) where += " AND m.REASON IS NOT NULL";
                else if (!filter.isEmpty()) throw bad("Tipo de movimento inválido");
                q = new Query("Movimentos de stock", "m.CREATED_DATE, p.CODE, p.NAME, CASE WHEN m.MOVEMENT_TYPE='ENTRY' THEN 'Entrada' ELSE 'Saída' END, CASE WHEN m.MOVEMENT_TYPE='ENTRY' THEN m.QUANTITY ELSE -m.QUANTITY END, COALESCE(u.SYMBOL,''), COALESCE(m.DESCRIPTION,'Não registada'), COALESCE(m.CREATED_BY,'Não registado')", where, "m.CREATED_DATE DESC, m.ID DESC", List.of(col("Data", "date"),col("Código", "text"),col("Produto", "text"),col("Tipo", "text"),col("Quantidade", "number"),col("Unidade", "text"),col("Origem / referência", "text"),col("Responsável", "text")), args);
            }
            default -> throw bad("Relatório inválido");
        }
        long count = type.equals("cash")
            ? jdbc.queryForObject("SELECT COUNT(*) FROM (SELECT 1" + q.from() + ") grouped", Long.class, args.toArray())
            : jdbc.queryForObject("SELECT COUNT(*)" + q.from(), Long.class, args.toArray());
        if (export && count > 10000) throw bad("O relatório ultrapassa 10 000 linhas. Reduza os filtros para exportar ou imprimir.");
        List<Metric> metrics = new ArrayList<>();
        if (type.equals("cash")) {
            // Um total por forma de pagamento, na ordem do enum; "Não registado" só aparece se houver vendas antigas no período.
            String totals = q.from().substring(0, q.from().indexOf(" GROUP BY"));
            var byMethod = new java.util.HashMap<String, BigDecimal>();
            jdbc.query("SELECT COALESCE(s.PAYMENT_METHOD,'NONE'), SUM(s.TOTAL_VALUE)" + totals + " GROUP BY s.PAYMENT_METHOD",
                rs -> { byMethod.put(rs.getString(1), rs.getBigDecimal(2)); }, args.toArray());
            metrics.add(new Metric("Total faturado", byMethod.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add), "money"));
            for (var method : mz.com.sgp.model.PaymentMethod.values())
                metrics.add(new Metric(method.label(), byMethod.getOrDefault(method.name(), BigDecimal.ZERO), "money"));
            if (byMethod.containsKey("NONE")) metrics.add(new Metric(NO_PAYMENT, byMethod.get("NONE"), "money"));
        } else metrics.add(new Metric(type.equals("sales") ? "Vendas concluídas" : "Registos", BigDecimal.valueOf(count), "number"));
        if (type.equals("sales")) {
            BigDecimal revenue = jdbc.queryForObject("SELECT COALESCE(SUM(s.TOTAL_VALUE),0)" + q.from(), BigDecimal.class, args.toArray());
            metrics.add(new Metric("Faturação", revenue, "money"));
            metrics.add(new Metric("Valor médio por venda", count == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(count), 2, java.math.RoundingMode.HALF_UP), "money"));
        }
        if (type.equals("movements")) {
            // Saídas por quebra, perda, consumo ou acerto, valorizadas ao preço de compra atual do produto.
            BigDecimal losses = jdbc.queryForObject("SELECT COALESCE(SUM(m.QUANTITY*p.PRICE),0)" + q.from()
                + " AND m.REASON IS NOT NULL AND m.MOVEMENT_TYPE='EXIT'", BigDecimal.class, args.toArray());
            metrics.add(new Metric("Perdas (preço de compra)", losses.setScale(2, java.math.RoundingMode.HALF_UP), "money"));
        }
        if (type.equals("stock")) {
            for (String[] status : new String[][]{{"Esgotados", "s.QUANTITY<=0"}, {"Stock baixo", "s.QUANTITY>0 AND s.QUANTITY<=5"}}) {
                long value = jdbc.queryForObject("SELECT COUNT(*)" + q.from() + " AND " + status[1], Long.class, args.toArray());
                metrics.add(new Metric(status[0], BigDecimal.valueOf(value), "number"));
            }
        }
        List<Object> pagedArgs = new ArrayList<>(args); pagedArgs.add(size); pagedArgs.add((long)page*size);
        List<List<Object>> rows = jdbc.query("SELECT " + q.select() + q.from() + " ORDER BY " + q.order() + " LIMIT ? OFFSET ?", (rs, index) -> {
            List<Object> row = new ArrayList<>();
            for (int i=1;i<=q.columns().size();i++) {
                Object value = rs.getObject(i);
                if (value instanceof java.sql.Timestamp date) value = date.toLocalDateTime().toString();
                if (value instanceof java.time.LocalDateTime date) value = date.toString();
                row.add(value == null ? "" : value);
            }
            return row;
        }, pagedArgs.toArray());
        String period = type.equals("stock") ? "Posição atual · stock baixo: até 5 unidades de medida" : from + " a " + to;
        if (!search.isEmpty() && !type.equals("sales") && !type.equals("cash")) period += " · Produto: " + search;
        boolean salesLike = type.equals("sales") || type.equals("cash");
        if (!seller.isEmpty() && salesLike) period += " · Registado por: " + seller;
        if (!filter.isEmpty() && salesLike) period += " · " + (filter.equals("NONE") ? NO_PAYMENT : mz.com.sgp.model.PaymentMethod.valueOf(filter).label());
        if (!filter.isEmpty() && !salesLike) period += " · " + switch(filter) { case "low" -> "Stock baixo"; case "empty" -> "Esgotado"; case "ENTRY" -> "Entradas"; case "ADJUST" -> "Quebras e ajustes"; default -> "Saídas"; };
        return new Report(q.title(), period, java.time.LocalDateTime.now().toString(), q.columns(), rows, count, metrics);
    }
}
