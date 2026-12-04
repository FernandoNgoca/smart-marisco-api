package mz.com.sgp.model;

/** Ações críticas guardadas no registo de atividade. */
public enum AuditAction {
	ORDER_COMPLETED("Pedido concluído"),
	ORDER_CANCELED("Pedido cancelado"),
	PRODUCT_PRICE("Preço alterado"),
	PRODUCT_DISABLED("Produto desativado"),
	CLIENT_DISABLED("Cliente desativado"),
	USER_DISABLED("Utilizador desativado"),
	USER_ENABLED("Utilizador reativado"),
	USER_ROLES("Permissões alteradas"),
	STOCK_ADJUSTED("Ajuste de stock"),
	SALE_DISCOUNTED("Desconto em venda");

	private final String label;

	AuditAction(String label) { this.label = label; }

	public String label() { return label; }
}
