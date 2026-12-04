package mz.com.sgp.services;

import java.text.Normalizer;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import mz.com.sgp.config.audit.entity.EntityState;
import mz.com.sgp.model.PaymentMethodEntity;
import mz.com.sgp.model.ReferenceMode;
import mz.com.sgp.repository.PaymentMethodRepository;

/** Formas de pagamento: a Nova venda só mostra as ativas; desativar mantém as vendas e relatórios antigos. */
@Service
public class PaymentMethodService {
    public record View(Long id, String code, String name, boolean requiresChange, ReferenceMode referenceMode, int sortOrder, boolean active) {}
    public record Request(String name, Boolean requiresChange, ReferenceMode referenceMode, Integer sortOrder, Boolean active) {}

    private final PaymentMethodRepository methods;

    public PaymentMethodService(PaymentMethodRepository methods) { this.methods = methods; }

    @Transactional(readOnly = true)
    public List<View> list(boolean activeOnly) {
        var all = activeOnly ? methods.findAllByStatusOrderBySortOrderAscNameAsc(EntityState.ACTIVE) : methods.findAllByOrderBySortOrderAscNameAsc();
        return all.stream().map(PaymentMethodService::view).toList();
    }

    /** Forma ativa com este código, para validar um pagamento. */
    @Transactional(readOnly = true)
    public Optional<PaymentMethodEntity> active(String code) {
        if (code == null || code.isBlank()) return Optional.empty();
        return methods.findByCode(code).filter(m -> m.getStatus() == EntityState.ACTIVE);
    }

    @Transactional
    public View create(Request request) {
        String name = name(request);
        if (methods.existsByNameIgnoreCase(name)) throw conflict("Já existe uma forma de pagamento com este nome.");
        var entity = new PaymentMethodEntity();
        entity.setCode(uniqueCode(name));
        apply(entity, request, name);
        if (request.sortOrder() == null)
            entity.setSortOrder(methods.findAll().stream().mapToInt(PaymentMethodEntity::getSortOrder).max().orElse(0) + 1);
        entity.setStatus(Boolean.FALSE.equals(request.active()) ? EntityState.INACTIVE : EntityState.ACTIVE);
        return view(methods.save(entity));
    }

    @Transactional
    public View update(Long id, Request request) {
        var entity = methods.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Forma de pagamento não encontrada."));
        String name = name(request);
        if (methods.existsByNameIgnoreCaseAndIdNot(name, id)) throw conflict("Já existe uma forma de pagamento com este nome.");
        apply(entity, request, name);
        if (request.active() != null) {
            var status = request.active() ? EntityState.ACTIVE : EntityState.INACTIVE;
            if (status == EntityState.INACTIVE && entity.getStatus() == EntityState.ACTIVE && methods.countByStatus(EntityState.ACTIVE) <= 1)
                throw conflict("Tem de existir pelo menos uma forma de pagamento ativa.");
            entity.setStatus(status);
        }
        return view(methods.save(entity));
    }

    private void apply(PaymentMethodEntity entity, Request request, String name) {
        entity.setName(name);
        if (request.requiresChange() != null) entity.setRequiresChange(request.requiresChange());
        if (request.referenceMode() != null) entity.setReferenceMode(request.referenceMode());
        // Com troco, o pagamento é em dinheiro: não há referência a pedir.
        if (entity.isRequiresChange()) entity.setReferenceMode(ReferenceMode.NONE);
        if (request.sortOrder() != null) {
            if (request.sortOrder() < 0 || request.sortOrder() > 999) throw bad("A ordem deve estar entre 0 e 999.");
            entity.setSortOrder(request.sortOrder());
        }
    }

    private static String name(Request request) {
        if (request == null || request.name() == null || request.name().trim().length() < 2 || request.name().trim().length() > 60)
            throw bad("Indique um nome entre 2 e 60 caracteres.");
        return request.name().trim();
    }

    /** Código fixo gerado a partir do nome: "Cartão / POS" → CARTAO_POS; acrescenta um número se já existir. */
    private String uniqueCode(String name) {
        String base = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
            .toUpperCase().replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
        if (base.isEmpty()) base = "PAGAMENTO";
        if (base.length() > 16) base = base.substring(0, 16);
        String code = base;
        for (int i = 2; methods.existsByCode(code) || code.equals("NONE"); i++) code = base + "_" + i;
        return code;
    }

    private static View view(PaymentMethodEntity m) {
        return new View(m.getId(), m.getCode(), m.getName(), m.isRequiresChange(), m.getReferenceMode(), m.getSortOrder(), m.getStatus() == EntityState.ACTIVE);
    }

    private static ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
}
