package mz.com.sgp.data.dto;

import java.math.BigDecimal;
import mz.com.sgp.model.AdjustmentReason;

/**
 * Pedido de ajuste de stock. Num acerto de contagem indica-se a quantidade contada;
 * nos outros motivos, a quantidade que sai.
 */
public record StockAdjustmentDTO(Long stockId, AdjustmentReason reason, BigDecimal quantity,
		BigDecimal countedQuantity, String note) {}
