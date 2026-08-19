package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.model.KPI;
import com.fastbi.api.fastbiapi.repository.KPIRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/kpis")
public class KPIController {

    @Autowired
    private KPIRepository kpiRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @PostMapping
    public ResponseEntity<KPI> createKPI(@RequestBody KPI kpi) {
        kpi.setId(UUID.randomUUID());
        kpi.setCreatedAt(java.time.LocalDateTime.now());
        kpi.setStatus("ACTIVE");
        KPI savedKPI = kpiRepository.save(kpi);
        return new ResponseEntity<>(savedKPI, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<KPI>> listKPIs(
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "name", required = false) String name) {

        String orgName = organizationName;

        // Build query
        String jpql = "SELECT k FROM KPI k WHERE k.organizationName = :orgName";
        Map<String, Object> params = new java.util.HashMap<>();
        params.put("orgName", orgName);

        if (category != null) {
            jpql += " AND k.category = :category";
            params.put("category", category);
        }
        if (status != null) {
            jpql += " AND k.status = :status";
            params.put("status", status);
        }
        if (code != null) {
            jpql += " AND k.code = :code";
            params.put("code", code);
        }
        if (name != null) {
            jpql += " AND k.name LIKE CONCAT('%', :name, '%')";
            params.put("name", name);
        }

        jpql += " ORDER BY k.createdAt DESC";

        var query = entityManager.createQuery(jpql, KPI.class);
        params.forEach(query::setParameter);
        List<KPI> kpis = query.getResultList();

        return ResponseEntity.ok(kpis);
    }

    @GetMapping("/{code}")
    public ResponseEntity<KPI> getKPI(
            @PathVariable("code") String code,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        Optional<KPI> kpi = kpiRepository.findByCodeAndOrganizationName(code, organizationName);

        if (kpi.isPresent()) {
            return ResponseEntity.ok(kpi.get());
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PutMapping("/{code}")
    public ResponseEntity<KPI> updateKPI(
            @PathVariable("code") String code,
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestBody KPI kpiDetails) {

        Optional<KPI> kpiOptional = kpiRepository.findByCodeAndOrganizationName(code, organizationName);

        if (kpiOptional.isPresent()) {
            KPI kpi = kpiOptional.get();
            kpi.setName(kpiDetails.getName());
            kpi.setDescription(kpiDetails.getDescription());
            kpi.setCategory(kpiDetails.getCategory());
            kpi.setStatus(kpiDetails.getStatus());
            kpi.setUpdatedAt(java.time.LocalDateTime.now());
            KPI updatedKPI = kpiRepository.save(kpi);
            return ResponseEntity.ok(updatedKPI);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/{code}")
    public ResponseEntity<Map<String, String>> deleteKPI(
            @PathVariable("code") String code,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        Optional<KPI> kpiOptional = kpiRepository.findByCodeAndOrganizationName(code, organizationName);

        if (kpiOptional.isPresent()) {
            kpiRepository.delete(kpiOptional.get());
            return ResponseEntity.ok(Map.of("message", "KPI deleted successfully"));
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/{code}/history")
    public ResponseEntity<List<KPI>> getKPIHistory(
            @PathVariable("code") String code,
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "limit", required = false, defaultValue = "50") int limit) {

        // For history, we'll return the KPI itself (in a real implementation,
        // this would be a separate KPIHistory entity)
        Optional<KPI> kpi = kpiRepository.findByCodeAndOrganizationName(code, organizationName);

        if (kpi.isPresent()) {
            List<KPI> history = new java.util.ArrayList<>();
            history.add(kpi.get());
            return ResponseEntity.ok(history);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}