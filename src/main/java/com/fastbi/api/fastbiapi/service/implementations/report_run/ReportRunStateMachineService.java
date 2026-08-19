package com.fastbi.api.fastbiapi.service.implementations.report_run;
import com.fastbi.api.fastbiapi.model.ReportTemplate;

import com.fastbi.api.fastbiapi.model.ReportRun;
import com.fastbi.api.fastbiapi.model.ReportRunStage;
import com.fastbi.api.fastbiapi.repository.ReportRunRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional
public class ReportRunStateMachineService {

    @Autowired
    private ReportRunRepository reportRunRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public ReportRun createRun(String organizationName, String templateName) {
        ReportRun run = new ReportRun(organizationName, templateName);
        run.setStatus(ReportRun.SCHEDULED);
        return reportRunRepository.save(run);
    }

    public ReportRun getRunById(UUID runId, String organizationName) {
        return reportRunRepository.findByIdAndOrganizationName(runId, organizationName)
                .orElseThrow(() -> new RuntimeException("Report run not found"));
    }

    public List<ReportRun> listRuns(String organizationName, String status) {
        String jpql;
        Map<String, Object> params = new HashMap<>();
        params.put("orgName", organizationName);

        if (status != null) {
            jpql = "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName AND r.status = :status ORDER BY r.createdAt DESC";
            params.put("status", status);
        } else {
            jpql = "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName ORDER BY r.createdAt DESC";
        }

        var query = entityManager.createQuery(jpql, ReportRun.class);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    public boolean validateTransition(ReportRun run, String newStatus) {
        return run.isValidTransition(newStatus);
    }

    public ReportRun transitionRun(ReportRun run, String newStatus) {
        if (!run.isValidTransition(newStatus)) {
            throw new RuntimeException("Invalid transition from " + run.getStatus() + " to " + newStatus);
        }

        run.setStatus(newStatus);
        run.setStartedAt(LocalDateTime.now());

        if (ReportRun.QUEUED.equals(newStatus) || ReportRun.GENERATING.equals(newStatus)) {
            ReportRunStage stage = new ReportRunStage();
            stage.setRunId(run.getId());
            stage.setStageName(newStatus);
            stage.setStatus(newStatus);
            // In a full implementation, we'd persist the stage
        }

        return reportRunRepository.save(run);
    }

    public ReportRun approveReview(ReportRun run) {
        if (ReportRun.REVIEW_PENDING.equals(run.getStatus()) || ReportRun.APPROVED.equals(run.getStatus())) {
            run.setStatus(ReportRun.APPROVED);
            return reportRunRepository.save(run);
        }
        throw new RuntimeException("Cannot approve run with status: " + run.getStatus());
    }

    public void incrementTemplateUsage(ReportTemplate template) {
        template.setUsageCount(template.getUsageCount() + 1);
        // Mark as delivered when usage reaches certain threshold
        if (template.getUsageCount() >= 10) {
            template.setActive(false);
        }
    }
}