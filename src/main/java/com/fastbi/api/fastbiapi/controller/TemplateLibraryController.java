package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.model.ReportTemplate;
import com.fastbi.api.fastbiapi.model.ReportTemplateVersion;
import com.fastbi.api.fastbiapi.repository.ReportTemplateRepository;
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
@RequestMapping("/api/v1/reports/templates")
public class TemplateLibraryController {

    @Autowired
    private ReportTemplateRepository templateRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @GetMapping
    public ResponseEntity<List<ReportTemplate>> listTemplates(
            @RequestParam(value = "organization_name", required = false) String organizationName,
            @RequestParam(value = "scope", required = false) String scope) {

        String orgName = organizationName;

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (orgName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.organizationName = :orgName";
            params.put("orgName", orgName);
        } else if (scope != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.scope = :scope";
            params.put("scope", scope);
        } else {
            jpql = "SELECT r FROM ReportTemplate r";
        }

        List<ReportTemplate> templates = findList(jpql, params, ReportTemplate.class);

        return ResponseEntity.ok(templates);
    }

    @PostMapping
    public ResponseEntity<ReportTemplate> createTemplate(
            @RequestParam(value = "organization_name", required = false) String organizationName,
            @RequestParam(value = "scope", required = true) String scope,
            @RequestParam(value = "name", required = true) String name,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "template_content", required = false) String templateContent) {

        ReportTemplate template = new ReportTemplate();
        template.setName(name);
        template.setDescription(description);
        template.setScope(scope);
        template.setTemplateContent(templateContent);
        template.setOrganizationName(organizationName != null ? organizationName : "platform");
        template.setVersion(1);
        template.setActive(true);

        ReportTemplate savedTemplate = templateRepository.save(template);
        return new ResponseEntity<>(savedTemplate, HttpStatus.CREATED);
    }

    @GetMapping("/{name}")
    public ResponseEntity<ReportTemplate> getTemplate(
            @PathVariable("name") String name,
            @RequestParam(value = "organization_name", required = false) String organizationName) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);
        } else {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name";
            params.put("name", name);
        }

        Optional<ReportTemplate> template = findOptional(jpql, params, ReportTemplate.class);

        return template.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/{name}")
    public ResponseEntity<ReportTemplate> updateTemplate(
            @PathVariable("name") String name,
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestBody Map<String, Object> updates) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);
        } else {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name";
            params.put("name", name);
        }

        Optional<ReportTemplate> optionalTemplate = findOptional(jpql, params, ReportTemplate.class);

        if (optionalTemplate.isPresent()) {
            ReportTemplate template = optionalTemplate.get();

            if (updates.containsKey("description")) {
                template.setDescription((String) updates.get("description"));
            }
            if (updates.containsKey("template_content")) {
                template.setTemplateContent((String) updates.get("template_content"));
            }
            if (updates.containsKey("is_active")) {
                template.setActive((Boolean) updates.get("is_active"));
            }

            ReportTemplate updatedTemplate = templateRepository.save(template);
            return ResponseEntity.ok(updatedTemplate);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{name}/clone")
    public ResponseEntity<ReportTemplate> cloneTemplate(
            @PathVariable("name") String name,
            @RequestParam(value = "organization_name", required = true) String organizationName,
            @RequestParam(value = "new_name", required = true) String newName,
            @RequestParam(value = "new_scope", required = true) String newScope) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);
        } else {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name";
            params.put("name", name);
        }

        Optional<ReportTemplate> optionalTemplate = findOptional(jpql, params, ReportTemplate.class);

        if (optionalTemplate.isPresent()) {
            ReportTemplate original = optionalTemplate.get();

            ReportTemplate cloned = new ReportTemplate();
            cloned.setName(newName);
            cloned.setDescription(original.getDescription() + " (cloned from " + original.getName() + ")");
            cloned.setScope(newScope);
            cloned.setTemplateContent(original.getTemplateContent());
            cloned.setOrganizationName(organizationName);
            cloned.setVersion(1);
            cloned.setActive(true);

            ReportTemplate savedClone = templateRepository.save(cloned);
            return new ResponseEntity<>(savedClone, HttpStatus.CREATED);
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/{name}/rollback/{version}")
    public ResponseEntity<?> rollbackTemplate(
            @PathVariable("name") String name,
            @PathVariable("version") int version,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);
        } else {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name";
            params.put("name", name);
        }

        Optional<ReportTemplate> optionalTemplate = findOptional(jpql, params, ReportTemplate.class);

        if (optionalTemplate.isPresent()) {
            ReportTemplate template = optionalTemplate.get();

            // Find the version to rollback to
            String rollbackJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
            List<ReportTemplateVersion> versions = entityManager.createQuery(rollbackJpql, ReportTemplateVersion.class)
                    .setParameter("templateId", template.getId())
                    .setParameter("version", version)
                    .getResultList();

            if (!versions.isEmpty()) {
                ReportTemplateVersion targetVersion = versions.get(0);

                template.setTemplateContent(targetVersion.getTemplateContent());
                template.setVersion(targetVersion.getVersionNumber());
                template.setActive(true);

                ReportTemplate rolledBack = templateRepository.save(template);
                return ResponseEntity.ok(rolledBack);
            } else {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Version " + version + " not found"));
            }
        } else {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/{name}/versions")
    public ResponseEntity<List<ReportTemplateVersion>> listVersions(
            @PathVariable("name") String name,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);

            // Get the template first to get its ID
            Optional<ReportTemplate> templateOpt = findOptional(jpql, params, ReportTemplate.class);

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                // Now get versions
                String versionsJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId ORDER BY v.versionNumber DESC";
                List<ReportTemplateVersion> versions = entityManager.createQuery(versionsJpql, ReportTemplateVersion.class)
                        .setParameter("templateId", templateId)
                        .getResultList();

                return ResponseEntity.ok(versions);
            }
        }

        return ResponseEntity.ok(java.util.Collections.emptyList());
    }

    @GetMapping("/{name}/versions/{version}")
    public ResponseEntity<ReportTemplateVersion> getVersion(
            @PathVariable("name") String name,
            @PathVariable("version") int version,
            @RequestParam(value = "organization_name", required = true) String organizationName) {

        String jpql;
        Map<String, Object> params = new java.util.HashMap<>();

        if (organizationName != null) {
            jpql = "SELECT r FROM ReportTemplate r WHERE r.name = :name AND r.organizationName = :orgName";
            params.put("name", name);
            params.put("orgName", organizationName);

            Optional<ReportTemplate> templateOpt = findOptional(jpql, params, ReportTemplate.class);

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                String versionJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
                Optional<ReportTemplateVersion> versionOpt = entityManager.createQuery(versionJpql, ReportTemplateVersion.class)
                        .setParameter("templateId", templateId)
                        .setParameter("version", version)
                        .getResultStream()
                        .findFirst();

                return versionOpt.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
            }
        }

        return ResponseEntity.notFound().build();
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