package mz.com.sgp.model;

/** Como o cliente pagou uma venda ou um pedido concluído. */
public enum PaymentMethod {
	CASH("Numerário"),
	MPESA("M-Pesa"),
	EMOLA("e-Mola"),
	CARD("Cartão / POS"),
	TRANSFER("Transferência");

	private final String label;

	PaymentMethod(String label) { this.label = label; }

	public String label() { return label; }
}
