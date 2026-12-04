package mz.com.sgp.data.dto;

import java.math.BigDecimal;
/**
 * Pagamento indicado ao finalizar: method é o código da forma de pagamento; o valor entregue só conta
 * nas formas com troco (numerário).
 */
public record PaymentDTO(String method, String reference, BigDecimal amountReceived) {}
