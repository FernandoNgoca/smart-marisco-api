package mz.com.sgp.controllers;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import mz.com.sgp.services.PaymentMethodService;

/** Leitura para quem vende; criar e alterar só o Gerente (regra geral de /api/** em SecurityConfig). */
@RestController
@RequestMapping("api/paymentMethod/v1")
public class PaymentMethodController {
    private final PaymentMethodService methods;

    public PaymentMethodController(PaymentMethodService methods) { this.methods = methods; }

    @GetMapping
    public List<PaymentMethodService.View> list(@RequestParam(defaultValue = "false") boolean active) { return methods.list(active); }

    @PostMapping
    public PaymentMethodService.View create(@RequestBody PaymentMethodService.Request request) { return methods.create(request); }

    @PutMapping("/{id}")
    public PaymentMethodService.View update(@PathVariable Long id, @RequestBody PaymentMethodService.Request request) { return methods.update(id, request); }
}
