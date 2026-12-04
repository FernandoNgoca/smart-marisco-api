package mz.com.sgp.data.dto;

import java.math.BigDecimal;
import mz.com.sgp.model.PaymentMethod;

/** Pagamento indicado ao finalizar: o valor entregue só conta em numerário, para calcular o troco. */
public record PaymentDTO(PaymentMethod method, String reference, BigDecimal amountReceived) {}
