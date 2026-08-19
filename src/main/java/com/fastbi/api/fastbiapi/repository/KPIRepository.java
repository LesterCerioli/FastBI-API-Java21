package com.fastbi.api.fastbiapi.repository;

import com.fastbi.api.fastbiapi.model.KPI;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface KPIRepository extends JpaRepository<KPI, UUID> {

    Optional<KPI> findByCodeAndOrganizationName(String code, String organizationName);

    List<KPI> findByOrganizationName(String organizationName);

    List<KPI> findByOrganizationNameAndCategory(String organizationName, String category);

    List<KPI> findByOrganizationNameAndStatus(String organizationName, String status);

    List<KPI> findByOrganizationNameAndCodeContaining(String organizationName, String codeFragment);

    List<KPI> findAllByOrganizationNameOrderByCreatedAtDesc(String organizationName);
}