package mz.com.sgp.services;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.model.CompanyProfileEntity;
import mz.com.sgp.repository.CompanyProfileRepository;

/** Dados da empresa usados no recibo, nos relatórios e nos ecrãs. Só o Administrador altera. */
@Service
public class CompanyService {
    /** logo é "" quando se usa o logótipo original da aplicação. */
    public record Company(String name, String nuit, String address, String phone, String email, String receiptFooter, String logo) {}

    public static final String DEFAULT_NAME = "Mariscos do Índico";
    private static final String PNG_PREFIX = "data:image/png;base64,";
    /** ~1,5 MB de imagem: chega para um logótipo nítido e mantém leve a resposta do login. */
    private static final int MAX_LOGO_CHARS = 2_000_000;
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CompanyProfileRepository profiles;

    public CompanyService(CompanyProfileRepository profiles) { this.profiles = profiles; }

    @Transactional(readOnly = true)
    public Company get() {
        return profiles.findById(CompanyProfileEntity.ID).map(CompanyService::view)
            .orElse(new Company(DEFAULT_NAME, "", "", "", "", "Obrigado pela preferência.", ""));
    }

    /** Logótipo em PNG para o Excel, ou null para usar o original. */
    @Transactional(readOnly = true)
    public byte[] logoPng() {
        String logo = get().logo();
        return logo.isEmpty() ? null : Base64.getDecoder().decode(logo.substring(PNG_PREFIX.length()));
    }

    @Transactional
    public Company update(Company request, String username) {
        if (request == null) throw bad("Indique os dados da empresa.");
        String name = clean(request.name());
        if (name.length() < 2 || name.length() > 120) throw bad("Indique o nome da empresa (2 a 120 caracteres).");
        String nuit = clean(request.nuit()).replaceAll("\\s", "");
        if (!nuit.isEmpty() && !nuit.matches("\\d{9}")) throw bad("O NUIT tem 9 dígitos.");
        String address = clean(request.address());
        if (address.length() > 200) throw bad("A morada deve ter no máximo 200 caracteres.");
        String phone = clean(request.phone());
        if (phone.length() > 30 || !phone.matches("[\\d\\s+()-]*")) throw bad("Indique um telefone válido.");
        String email = clean(request.email());
        if (!email.isEmpty() && (email.length() > 120 || !EMAIL.matcher(email).matches())) throw bad("Indique um email válido.");
        String footer = clean(request.receiptFooter());
        if (footer.length() > 200) throw bad("O rodapé do recibo deve ter no máximo 200 caracteres.");
        String logo = request.logo() == null ? "" : request.logo().trim();
        if (!logo.isEmpty()) validateLogo(logo);

        var entity = profiles.findById(CompanyProfileEntity.ID).orElseGet(CompanyProfileEntity::new);
        entity.setName(name);
        entity.setNuit(nuit.isEmpty() ? null : nuit);
        entity.setAddress(empty(address));
        entity.setPhone(empty(phone));
        entity.setEmail(empty(email));
        entity.setReceiptFooter(empty(footer));
        entity.setLogo(empty(logo));
        entity.setUpdatedBy(username);
        entity.setUpdatedDate(LocalDateTime.now());
        return view(profiles.save(entity));
    }

    /** Só PNG (a web converte o ficheiro escolhido), com conteúdo PNG real e tamanho limitado. */
    private static void validateLogo(String logo) {
        if (!logo.startsWith(PNG_PREFIX) || logo.length() > MAX_LOGO_CHARS) throw bad("O logótipo deve ser uma imagem PNG até 1,5 MB.");
        try {
            byte[] bytes = Base64.getDecoder().decode(logo.substring(PNG_PREFIX.length()));
            if (bytes.length < 8 || (bytes[0] & 0xFF) != 0x89 || bytes[1] != 'P' || bytes[2] != 'N' || bytes[3] != 'G')
                throw bad("O logótipo deve ser uma imagem PNG até 1,5 MB.");
        } catch (IllegalArgumentException e) {
            throw bad("O logótipo deve ser uma imagem PNG até 1,5 MB.");
        }
    }

    private static Company view(CompanyProfileEntity e) {
        return new Company(e.getName(), orEmpty(e.getNuit()), orEmpty(e.getAddress()), orEmpty(e.getPhone()), orEmpty(e.getEmail()),
            orEmpty(e.getReceiptFooter()), orEmpty(e.getLogo()));
    }

    private static String clean(String value) { return value == null ? "" : value.trim(); }
    private static String orEmpty(String value) { return value == null ? "" : value; }
    private static String empty(String value) { return value.isEmpty() ? null : value; }
    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
}
