package com.fastbi.api.fastbiapi.repository;

import com.fastbi.api.fastbiapi.model.ReportRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportRunRepository extends JpaRepository<ReportRun, UUID> {

    List<ReportRun> findByOrganizationName(String organizationName);

    List<ReportRun> findByOrganizationNameAndTemplateName(String organizationName, String templateName);

    List<ReportRun> findByOrganizationNameAndStatus(String organizationName, String status);

    List<ReportRun> findByParentRunIdAndOrganizationName(UUID parentRunId, String organizationName);

    List<ReportRun> findAllByOrganizationNameOrderByCreatedAtDesc(String organizationName);

    Optional<ReportRun> findByIdAndOrganizationName(UUID id, String organizationName);
}