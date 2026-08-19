package com.fastbi.api.fastbiapi.service.implementations.report_template_library;

import com.fastbi.api.fastbiapi.model.ReportTemplate;
import com.fastbi.api.fastbiapi.model.ReportTemplateSection;
import com.fastbi.api.fastbiapi.model.ReportTemplateVersion;
import com.fastbi.api.fastbiapi.repository.ReportTemplateRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@Transactional
public class TemplateLibraryService {

    @Autowired
    private ReportTemplateRepository templateRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public ReportTemplate createTemplate(String name, String description, String scope,
                                          String templateContent, String organizationName) {
        ReportTemplate template = new ReportTemplate();
        template.setName(name);
        template.setDescription(description);
        template.setScope(scope);
        template.setTemplateContent(templateContent);
        template.setOrganizationName(organizationName);
        template.setVersion(1);
        template.setActive(true);

        return templateRepository.save(template);
    }

    public ReportTemplate getTemplate(String name, String organizationName) {
        String jpql;
        Map<String, Object> params = new HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);
        } else {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name";
            params.put("name", name);
        }

        try {
            return findOptional(jpql, params, ReportTemplate.class).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    public ReportTemplate updateTemplate(String name, String organizationName,
                                          Map<String, Object> updates) {
        ReportTemplate template = getTemplate(name, organizationName);
        if (template == null) {
            return null;
        }

        if (updates.containsKey("description")) {
            template.setDescription((String) updates.get("description"));
        }
        if (updates.containsKey("template_content")) {
            template.setTemplateContent((String) updates.get("template_content"));
        }
        if (updates.containsKey("is_active")) {
            template.setActive((Boolean) updates.get("is_active"));
        }

        // Auto-snapshot: create a new version before updating
        ReportTemplateVersion snapshot = new ReportTemplateVersion();
        snapshot.setTemplateId(template.getId());
        snapshot.setVersionNumber(template.getVersion());
        snapshot.setTemplateContent(template.getTemplateContent());
        snapshot.setDescription("Snapshot before update " + template.getVersion());
        snapshot.setCreatedBy("system");
        snapshot.setCreatedAt(java.time.LocalDateTime.now());

        template.setVersion(template.getVersion() + 1);
        templateRepository.save(template);

        // Save the snapshot
        // In full implementation, would save ReportTemplateVersion entity

        return template;
    }

    public ReportTemplate cloneTemplate(String name, String organizationName, String newName,
                                         String newScope) {
        ReportTemplate original = getTemplate(name, organizationName);
        if (original == null) {
            return null;
        }

        ReportTemplate cloned = new ReportTemplate();
        cloned.setName(newName);
        cloned.setDescription(original.getDescription() + " (cloned from " + original.getName() + ")");
        cloned.setScope(newScope);
        cloned.setTemplateContent(original.getTemplateContent());
        cloned.setOrganizationName(organizationName);
        cloned.setVersion(1);
        cloned.setActive(true);

        return templateRepository.save(cloned);
    }

    public ReportTemplate rollbackTemplate(String name, int version, String organizationName) {
        ReportTemplate template = getTemplate(name, organizationName);
        if (template == null) {
            return null;
        }

        // Find the version to rollback to
        String jpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
        List<ReportTemplateVersion> versions = entityManager.createQuery(jpql, ReportTemplateVersion.class)
                .setParameter("templateId", template.getId())
                .setParameter("version", version)
                .getResultList();

        if (!versions.isEmpty()) {
            ReportTemplateVersion targetVersion = versions.get(0);

            template.setTemplateContent(targetVersion.getTemplateContent());
            template.setVersion(targetVersion.getVersionNumber());
            template.setActive(true);

            return templateRepository.save(template);
        }

        return null;
    }

    public List<ReportTemplate> listByOrganization(String organizationName) {
        String jpql = "SELECT r FROM ReportTemplate r WHERE r.organizationName = :orgName ORDER BY r.version DESC";
        Map<String, Object> params = new HashMap<>();
        params.put("orgName", organizationName);

        return findList(jpql, params, ReportTemplate.class);
    }

    public List<ReportTemplateVersion> listVersions(String name, String organizationName) {
        String jpql;
        Map<String, Object> params = new HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);

            Optional<ReportTemplate> templateOpt = findOptional(jpql, params, ReportTemplate.class);

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                String versionsJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId ORDER BY v.versionNumber DESC";
                return entityManager.createQuery(versionsJpql, ReportTemplateVersion.class)
                        .setParameter("templateId", templateId)
                        .getResultList();
            }
        }

        return new ArrayList<>();
    }

    public ReportTemplateVersion getVersion(String name, int version, String organizationName) {
        String jpql;
        Map<String, Object> params = new HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);

            Optional<ReportTemplate> templateOpt = findOptional(jpql, params, ReportTemplate.class);

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                String versionJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
                return entityManager.createQuery(versionJpql, ReportTemplateVersion.class)
                        .setParameter("templateId", templateId)
                        .setParameter("version", version)
                        .getResultStream()
                        .findFirst()
                        .orElse(null);
            }
        }

        return null;
    }

    private <T> List<T> findList(String jpql, Map<String, Object> params, Class<T> type) {
        var query = entityManager.createQuery(jpql, type);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    private <T> Optional<T> findOptional(String jpql, Map<String, Object> params, Class<T> type) {
        var query = entityManager.createQuery(jpql, type);
        params.forEach(query::setParameter);
        return query.getResultStream().findFirst();
    }
}