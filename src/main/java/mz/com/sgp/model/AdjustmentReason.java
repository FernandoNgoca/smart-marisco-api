package mz.com.sgp.model;

/** Motivo de um ajuste manual de stock; vendas, pedidos e entradas não têm motivo. */
public enum AdjustmentReason {
	BREAKAGE("Quebra de peso / descongelamento"),
	SPOILAGE("Produto estragado"),
	INTERNAL_USE("Consumo interno"),
	COUNT("Acerto de contagem");

	private final String label;

	AdjustmentReason(String label) { this.label = label; }

	public String label() { return label; }
}
