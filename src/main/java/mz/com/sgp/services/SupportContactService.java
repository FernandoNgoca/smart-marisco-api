package mz.com.sgp.services;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Contactos de suporte mostrados na tela de Suporte, editáveis pelo Administrador. */
@Service
public class SupportContactService {
    /** Campos vazios ficam como "" para a tela mostrar a mensagem de contactos indisponíveis. */
    public record SupportContact(String email, String whatsapp, String hours) {}

    private static final String EMAIL = "support.email", WHATSAPP = "support.whatsapp", HOURS = "support.hours";
    private static final Pattern EMAIL_FORMAT = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final JdbcTemplate jdbc;

    public SupportContactService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public SupportContact get() {
        var values = new HashMap<String, String>();
        jdbc.query("SELECT SETTING_KEY, SETTING_VALUE FROM APP_SETTING WHERE SETTING_KEY IN (?,?,?)",
            rs -> { values.put(rs.getString(1), rs.getString(2)); }, EMAIL, WHATSAPP, HOURS);
        return new SupportContact(values.getOrDefault(EMAIL, ""), values.getOrDefault(WHATSAPP, ""), values.getOrDefault(HOURS, ""));
    }

    @Transactional
    public SupportContact update(SupportContact request, String username) {
        if (request == null) throw bad("Indique os contactos de suporte.");
        String email = clean(request.email());
        String whatsapp = clean(request.whatsapp()).replaceAll("[\\s().-]", "");
        String hours = clean(request.hours());
        if (!email.isEmpty() && (email.length() > 120 || !EMAIL_FORMAT.matcher(email).matches()))
            throw bad("Indique um email válido.");
        if (whatsapp.startsWith("+")) whatsapp = whatsapp.substring(1);
        // Número internacional sem o "+": indicativo do país e número, por exemplo 258841234567.
        if (!whatsapp.isEmpty() && !whatsapp.matches("\\d{9,15}"))
            throw bad("Indique o WhatsApp com o indicativo do país, por exemplo 258 84 123 4567.");
        if (hours.length() > 120) throw bad("O horário deve ter no máximo 120 caracteres.");
        save(EMAIL, email, username);
        save(WHATSAPP, whatsapp, username);
        save(HOURS, hours, username);
        return get();
    }

    private void save(String key, String value, String username) {
        jdbc.update("DELETE FROM APP_SETTING WHERE SETTING_KEY=?", key);
        jdbc.update("INSERT INTO APP_SETTING (SETTING_KEY, SETTING_VALUE, UPDATED_BY, UPDATED_DATE) VALUES (?,?,?,?)",
            key, value, username, LocalDateTime.now());
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }

    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
