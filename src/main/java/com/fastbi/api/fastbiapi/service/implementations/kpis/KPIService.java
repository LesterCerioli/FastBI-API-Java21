package com.fastbi.api.fastbiapi.service.implementations.kpis;

import com.fastbi.api.fastbiapi.model.KPI;
import com.fastbi.api.fastbiapi.repository.KPIRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional
public class KPIService {

    @Autowired
    private KPIRepository kpiRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public KPI createKPI(KPI kpi) {
        kpi.setId(java.util.UUID.randomUUID());
        kpi.setCreatedAt(java.time.LocalDateTime.now());
        kpi.setStatus("ACTIVE");
        return kpiRepository.save(kpi);
    }

    public KPI getKPIById(UUID kpiId, String organizationName) {
        return kpiRepository.findByCodeAndOrganizationName(kpiId.toString(), organizationName)
                .orElseThrow(() -> new RuntimeException("KPI not found"));
    }

    public List<KPI> listKPIs(String organizationName, String category, String status,
                              String code, String name) {
        String jpql = "SELECT k FROM KPI k WHERE k.organizationName = :orgName";
        Map<String, Object> params = new HashMap<>();
        params.put("orgName", organizationName);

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
        return query.getResultList();
    }

    public KPI updateKPI(UUID kpiId, String organizationName, KPI kpiDetails) {
        KPI kpi = getKPIById(kpiId, organizationName);
        kpi.setName(kpiDetails.getName());
        kpi.setDescription(kpiDetails.getDescription());
        kpi.setCategory(kpiDetails.getCategory());
        kpi.setStatus(kpiDetails.getStatus());
        kpi.setUpdatedAt(java.time.LocalDateTime.now());
        return kpiRepository.save(kpi);
    }

    public void deleteKPI(UUID kpiId, String organizationName, String deletedBy, String reason) {
        KPI kpi = getKPIById(kpiId, organizationName);
        kpi.setDeletedAt(java.time.LocalDateTime.now());
        kpiRepository.save(kpi);
    }
}