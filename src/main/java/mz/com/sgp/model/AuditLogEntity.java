package mz.com.sgp.model;

import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Linha do registo de atividade (migração V15). O AuditService escreve e lê por SQL;
 * o mapeamento existe para o esquema gerado nos testes ter a mesma tabela.
 */
@Entity
@Table(name = "AUDIT_LOG")
public class AuditLogEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ID")
	private Long id;

	@Column(name = "CREATED_DATE", nullable = false)
	private LocalDateTime createdDate;

	@Column(name = "USERNAME", length = 20)
	private String username;

	@Column(name = "ACTION", length = 40, nullable = false)
	private String action;

	@Column(name = "ENTITY_TYPE", length = 30, nullable = false)
	private String entityType;

	@Column(name = "ENTITY_ID")
	private Long entityId;

	@Column(name = "SUMMARY", length = 255, nullable = false)
	private String summary;

	public Long getId() { return id; }
	public LocalDateTime getCreatedDate() { return createdDate; }
	public String getUsername() { return username; }
	public String getAction() { return action; }
	public String getEntityType() { return entityType; }
	public Long getEntityId() { return entityId; }
	public String getSummary() { return summary; }
}
