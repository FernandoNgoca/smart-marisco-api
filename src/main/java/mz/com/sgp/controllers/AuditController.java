package mz.com.sgp.controllers;

import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import mz.com.sgp.services.AuditService;

/** Só leitura, para Administrador e Gerente (SecurityConfig). Não há escrita: o registo é feito pelos serviços. */
@RestController
@RequestMapping("api/audit/v1")
public class AuditController {
    private final AuditService audit;

    public AuditController(AuditService audit) { this.audit = audit; }

    @GetMapping
    public AuditService.Page search(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "") String user, @RequestParam(defaultValue = "") String action,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return audit.search(from, to, user, action, page, size);
    }

    @GetMapping("/entity/{type}/{id}")
    public List<AuditService.Entry> forEntity(@PathVariable String type, @PathVariable Long id) {
        return audit.forEntity(type, id);
    }
}
