package mz.com.sgp.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.config.audit.AuditorAwareImpl;
import mz.com.sgp.model.AuditAction;

/**
 * Registo de atividade das ações críticas. Grava na mesma transação da ação, por isso uma ação que falha
 * não deixa registo; e só acrescenta linhas, nunca as altera.
 */
@Service
public class AuditService {
    public record Entry(long id, String date, String user, String action, String actionLabel, String entityType, Long entityId, String summary) {}
    public record Page(List<Entry> items, long totalElements) {}

    private final JdbcTemplate jdbc;
    private final AuditorAwareImpl auditor;

    public AuditService(JdbcTemplate jdbc, AuditorAwareImpl auditor) { this.jdbc = jdbc; this.auditor = auditor; }

    @Transactional
    public void record(AuditAction action, String entityType, Long entityId, String summary) {
        String text = summary.length() > 255 ? summary.substring(0, 252) + "..." : summary;
        jdbc.update("INSERT INTO AUDIT_LOG (CREATED_DATE, USERNAME, ACTION, ENTITY_TYPE, ENTITY_ID, SUMMARY) VALUES (?,?,?,?,?,?)",
            LocalDateTime.now(), auditor.getCurrentAuditor().orElse(null), action.name(), entityType, entityId, text);
    }

    @Transactional(readOnly = true)
    public Page search(LocalDate from, LocalDate to, String user, String action, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw bad("Paginação inválida");
        if (from != null && to != null && from.isAfter(to)) throw bad("Período inválido");
        var where = new StringBuilder(" FROM AUDIT_LOG WHERE 1=1");
        var args = new ArrayList<Object>();
        if (from != null) { where.append(" AND CREATED_DATE>=?"); args.add(from.atStartOfDay()); }
        if (to != null) { where.append(" AND CREATED_DATE<?"); args.add(to.plusDays(1).atStartOfDay()); }
        if (user != null && !user.isBlank()) { where.append(" AND USERNAME=?"); args.add(user.trim()); }
        if (action != null && !action.isBlank()) {
            try { AuditAction.valueOf(action); } catch (IllegalArgumentException e) { throw bad("Ação inválida"); }
            where.append(" AND ACTION=?"); args.add(action);
        }
        long total = jdbc.queryForObject("SELECT COUNT(*)" + where, Long.class, args.toArray());
        var paged = new ArrayList<Object>(args); paged.add(size); paged.add((long) page * size);
        return new Page(jdbc.query("SELECT ID, CREATED_DATE, USERNAME, ACTION, ENTITY_TYPE, ENTITY_ID, SUMMARY" + where
            + " ORDER BY CREATED_DATE DESC, ID DESC LIMIT ? OFFSET ?", (rs, i) -> entry(rs), paged.toArray()), total);
    }

    /** Histórico de um registo (por exemplo, os preços de um produto), do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<Entry> forEntity(String entityType, Long entityId) {
        return jdbc.query("SELECT ID, CREATED_DATE, USERNAME, ACTION, ENTITY_TYPE, ENTITY_ID, SUMMARY FROM AUDIT_LOG"
            + " WHERE ENTITY_TYPE=? AND ENTITY_ID=? ORDER BY CREATED_DATE DESC, ID DESC LIMIT 50", (rs, i) -> entry(rs), entityType, entityId);
    }

    /** Valor em meticais como no resto da app: 1 234,50 MT. */
    public static String money(BigDecimal value) {
        if (value == null) return "—";
        var symbols = new DecimalFormatSymbols(new Locale("pt", "PT"));
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.00", symbols).format(value.setScale(2, RoundingMode.HALF_UP)) + " MT";
    }

    /** Quantidade com até 3 casas: 199 476,5. */
    public static String quantity(BigDecimal value) {
        var symbols = new DecimalFormatSymbols(new Locale("pt", "PT"));
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.###", symbols).format(value);
    }

    private static Entry entry(java.sql.ResultSet rs) throws java.sql.SQLException {
        String action = rs.getString(4);
        String label;
        try { label = AuditAction.valueOf(action).label(); } catch (IllegalArgumentException e) { label = action; }
        long entityId = rs.getLong(6);
        return new Entry(rs.getLong(1), rs.getTimestamp(2).toLocalDateTime().toString(), rs.getString(3), action, label,
            rs.getString(5), rs.wasNull() ? null : entityId, rs.getString(7));
    }

    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
