package mz.com.sgp.controllers;

import java.security.Principal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import mz.com.sgp.services.SupportContactService;
import mz.com.sgp.services.SupportContactService.SupportContact;

/** Configurações gerais. Leitura para qualquer utilizador autenticado; alteração só pelo Administrador (SecurityConfig). */
@RestController
@RequestMapping("api/settings/v1")
public class SettingsController {
    private final SupportContactService contacts;

    public SettingsController(SupportContactService contacts) { this.contacts = contacts; }

    @GetMapping("/support")
    public SupportContact support() { return contacts.get(); }

    @PutMapping("/support")
    public SupportContact updateSupport(@RequestBody SupportContact request, Principal principal) {
        return contacts.update(request, principal.getName());
    }
}
