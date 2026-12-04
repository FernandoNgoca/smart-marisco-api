package mz.com.sgp.controllers;

import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import mz.com.sgp.services.CompanyService;
import mz.com.sgp.services.SupportContactService;
import mz.com.sgp.services.SupportContactService.SupportContact;

/** Configurações gerais. Leitura para qualquer utilizador autenticado; alteração só pelo Administrador (SecurityConfig). */
@RestController
@RequestMapping("api/settings/v1")
public class SettingsController {
    private final SupportContactService contacts;
    private final CompanyService company;

    public SettingsController(SupportContactService contacts, CompanyService company) { this.contacts = contacts; this.company = company; }

    /** Público: o login mostra o nome e o logótipo antes de haver sessão. */
    @GetMapping("/company")
    public CompanyService.Company company() { return company.get(); }

    @PutMapping("/company")
    public CompanyService.Company updateCompany(@RequestBody CompanyService.Company request, Principal principal) {
        return company.update(request, principal.getName());
    }

    @GetMapping("/support")
    public SupportContact support() { return contacts.get(); }

    @PutMapping("/support")
    public SupportContact updateSupport(@RequestBody SupportContact request, Principal principal) {
        return contacts.update(request, principal.getName());
    }
}
