package com.fastbi.api.fastbiapi.repository;

import com.fastbi.api.fastbiapi.model.ReportRun;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReportRunRepository extends JpaRepository<ReportRun, UUID> {

    List<ReportRun> findByOrganizationName(String organizationName);

    List<ReportRun> findByOrganizationAndTemplate(String organizationName, String templateName);

    List<ReportRun> findByOrganizationAndStatus(String organizationName, String status);

    List<ReportRun> findByParentRunId(UUID parentRunId, String organizationName);

    List<ReportRun> findAllByOrganizationOrderByCreatedAtDesc(String organizationName);

    Optional<ReportRun> findByIdAndOrganization(UUID id, String organizationName);
}