package mz.com.sgp.model;

import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

/** Dados da empresa (migração V17): uma só linha, com ID 1. */
@Entity
@Table(name = "COMPANY_PROFILE")
public class CompanyProfileEntity {
	public static final long ID = 1L;

	@Id
	@Column(name = "ID")
	private Long id = ID;

	@Column(name = "NAME", nullable = false, length = 120)
	private String name;

	@Column(name = "NUIT", length = 9)
	private String nuit;

	@Column(name = "ADDRESS", length = 200)
	private String address;

	@Column(name = "PHONE", length = 30)
	private String phone;

	@Column(name = "EMAIL", length = 120)
	private String email;

	@Column(name = "RECEIPT_FOOTER", length = 200)
	private String receiptFooter;

	/** PNG em data URL (data:image/png;base64,...); vazio usa o logótipo original. */
	@Lob
	@Column(name = "LOGO", columnDefinition = "MEDIUMTEXT")
	private String logo;

	@Column(name = "UPDATED_BY", length = 20)
	private String updatedBy;

	@Column(name = "UPDATED_DATE")
	private LocalDateTime updatedDate;

	public Long getId() { return id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getNuit() { return nuit; }
	public void setNuit(String nuit) { this.nuit = nuit; }
	public String getAddress() { return address; }
	public void setAddress(String address) { this.address = address; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getReceiptFooter() { return receiptFooter; }
	public void setReceiptFooter(String receiptFooter) { this.receiptFooter = receiptFooter; }
	public String getLogo() { return logo; }
	public void setLogo(String logo) { this.logo = logo; }
	public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
	public void setUpdatedDate(LocalDateTime updatedDate) { this.updatedDate = updatedDate; }
}
