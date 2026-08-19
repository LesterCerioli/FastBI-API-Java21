package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.model.ReportRun;
import com.fastbi.api.fastbiapi.model.ReportRunStage;
import com.fastbi.api.fastbiapi.repository.ReportRunRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports/runs")
public class ReportRunController {

    @Autowired
    private ReportRunRepository reportRunRepository;

    @PostMapping
    public ResponseEntity<ReportRun> createRun(
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "template_name", required = true) String templateName) {

        ReportRun run = new ReportRun(organizationName, templateName);
        run.setStatus(ReportRun.SCHEDULED);
        ReportRun savedRun = reportRunRepository.save(run);
        return new ResponseEntity<>(savedRun, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<ReportRun>> listRuns(
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "status", required = false) String status) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (status != null) {
            jpql = "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName AND r.status = :status ORDER BY r.createdAt DESC";
            params.put("orgName", organizationName);
            params.put("status", status);
        } else {
            jpql = "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName ORDER BY r.createdAt DESC";
            params.put("orgName", organizationName);
        }

        List<ReportRun> runs = reportRunRepository.getEntityManager()
                .createQuery(jpql, ReportRun.class)
                .setParameters(params)
                .getResultList();

        return ResponseEntity.ok(runs);
    }

    @GetMapping("/{created_at}")
    public ResponseEntity<ReportRun> getRun(
            @PathVariable("created_at") String createdAt,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        // In a real implementation, created_at would be a timestamp
        // For now, we'll search by organization and return the most recent
        List<ReportRun> runs = listRuns(organizationName).getBody();

        if (runs != null && !runs.isEmpty()) {
            return ResponseEntity.ok(runs.get(0));
        }

        return ResponseEntity.notFound().build();
    }

    @PostMapping("/{created_at}/transition")
    public ResponseEntity<Map<String, String>> transitionRun(
            @PathVariable("created_at") String createdAt,
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "new_status") String newStatus) {

        List<ReportRun> runs = reportRunRepository.getEntityManager()
                .createQuery(
                        "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName ORDER BY r.createdAt DESC",
                        ReportRun.class)
                .setParameter("orgName", organizationName)
                .getResultList();

        if (runs.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Report run not found"));
        }

        ReportRun run = runs.get(0);

        if (run.isValidTransition(newStatus)) {
            run.setStatus(newStatus);
            run.setStartedAt(LocalDateTime.now());

            // Add stage transition
            ReportRunStage stage = new ReportRunStage();
            stage.setRunId(run.getId());
            stage.setStageName(run.getStatus());
            stage.setStatus(run.getStatus());
            reportRunRepository.getEntityManager()
                    .createNativeQuery("INSERT INTO report_run_stages (run_id, stage_name, started_at, status) VALUES (?, ?, NOW(), ?)")
                    .setParameter(1, run.getId())
                    .setParameter(2, run.getStatus())
                    .setParameter(3, run.getStatus())
                    .executeUpdate();

            reportRunRepository.save(run);
            return ResponseEntity.ok(Map.of("message", "Transition to " + newStatus + " successful"));
        } else {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Invalid transition from " + run.getStatus() + " to " + newStatus));
        }
    }

    @PostMapping("/{created_at}/approve")
    public ResponseEntity<Map<String, String>> approveReview(
            @PathVariable("created_at") String createdAt,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        List<ReportRun> runs = reportRunRepository.getEntityManager()
                .createQuery(
                        "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName ORDER BY r.createdAt DESC",
                        ReportRun.class)
                .setParameter("orgName", organizationName)
                .getResultList();

        if (runs.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Report run not found"));
        }

        ReportRun run = runs.get(0);

        if (ReportRun.APPROVED.equals(run.getStatus()) || ReportRun.REVIEW_PENDING.equals(run.getStatus())) {
            run.setStatus(ReportRun.APPROVED);
            reportRunRepository.save(run);
            return ResponseEntity.ok(Map.of("message", "Review approved"));
        }

        return ResponseEntity.badRequest()
                .body(Map.of("error", "Cannot approve run with status: " + run.getStatus()));
    }

    @GetMapping("/:stage_started_at")
    public ResponseEntity<List<ReportRun>> getRunsByStageStartedAt(
            @RequestParam(value = "stage_started_at") String stageStartedAt,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        String jpql = "SELECT r FROM ReportRun r WHERE r.organizationName = :orgName AND r.started_at >= :stageStartedAt ORDER BY r.startedAt DESC";
        Map<String, Object> params = new java.util.HashMap<>();
        params.put("orgName", organizationName);
        params.put("stageStartedAt", stageStartedAt);

        List<ReportRun> runs = reportRunRepository.getEntityManager()
                .createQuery(jpql, ReportRun.class)
                .setParameters(params)
                .getResultList();

        return ResponseEntity.ok(runs);
    }
}