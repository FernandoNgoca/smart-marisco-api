package mz.com.sgp.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import mz.com.sgp.model.CompanyProfileEntity;

public interface CompanyProfileRepository extends JpaRepository<CompanyProfileEntity, Long> {}
