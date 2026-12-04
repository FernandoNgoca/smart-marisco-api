package mz.com.sgp.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import mz.com.sgp.config.audit.entity.AuditableEntity;

/** Forma de pagamento configurável. O código é fixo depois de criado; o nome pode mudar. */
@Entity
@Table(name = "PAYMENT_METHOD")
public class PaymentMethodEntity extends AuditableEntity {
	private static final long serialVersionUID = 1L;

	@Column(name = "CODE", nullable = false, length = 20, unique = true, updatable = false)
	private String code;

	@Column(name = "NAME", nullable = false, length = 60, unique = true)
	private String name;

	/** Pede o valor entregue e calcula o troco (numerário). */
	@Column(name = "REQUIRES_CHANGE", nullable = false)
	private boolean requiresChange;

	@Enumerated(EnumType.STRING)
	@Column(name = "REFERENCE_MODE", nullable = false, length = 10)
	private ReferenceMode referenceMode = ReferenceMode.OPTIONAL;

	@Column(name = "SORT_ORDER", nullable = false)
	private int sortOrder;

	public String getCode() { return code; }
	public void setCode(String code) { this.code = code; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public boolean isRequiresChange() { return requiresChange; }
	public void setRequiresChange(boolean requiresChange) { this.requiresChange = requiresChange; }
	public ReferenceMode getReferenceMode() { return referenceMode; }
	public void setReferenceMode(ReferenceMode referenceMode) { this.referenceMode = referenceMode; }
	public int getSortOrder() { return sortOrder; }
	public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
