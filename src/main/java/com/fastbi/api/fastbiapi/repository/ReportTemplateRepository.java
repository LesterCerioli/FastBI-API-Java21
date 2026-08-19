package com.fastbi.api.fastbiapi.repository;

import com.fastbi.api.fastbiapi.model.ReportTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportTemplateRepository extends JpaRepository<ReportTemplate, UUID> {

    Optional<ReportTemplate> findByName(String name);

    List<ReportTemplate> findByOrganizationName(String organizationName);

    List<ReportTemplate> findByScope(String scope);

    List<ReportTemplate> findAllByOrganizationNameOrderByVersionDesc(String organizationName);

    List<ReportTemplate> findByParentTemplateId(UUID parentId);
}