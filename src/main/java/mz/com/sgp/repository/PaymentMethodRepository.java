package mz.com.sgp.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import mz.com.sgp.config.audit.entity.EntityState;
import mz.com.sgp.model.PaymentMethodEntity;

public interface PaymentMethodRepository extends JpaRepository<PaymentMethodEntity, Long> {
	Optional<PaymentMethodEntity> findByCode(String code);
	List<PaymentMethodEntity> findAllByOrderBySortOrderAscNameAsc();
	List<PaymentMethodEntity> findAllByStatusOrderBySortOrderAscNameAsc(EntityState status);
	boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
	boolean existsByNameIgnoreCase(String name);
	boolean existsByCode(String code);
	long countByStatus(EntityState status);
}
