package com.fastbi.api.fastbiapi.controller;

import com.fastbi.api.fastbiapi.model.ReportTemplate;
import com.fastbi.api.fastbiapi.model.ReportTemplateVersion;
import com.fastbi.api.fastbiapi.model.ReportTemplateSection;
import com.fastbi.api.fastbiapi.repository.ReportTemplateRepository;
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

        List<ReportTemplate> templates = templateRepository.getEntityManager()
                .createQuery(jpql, ReportTemplate.class)
                .setParameters(params)
                .getResultList();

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

        Optional<ReportTemplate> template = templateRepository.getEntityManager()
                .createQuery(jpql, ReportTemplate.class)
                .setParameters(params)
                .getSingleResult();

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

        Optional<ReportTemplate> optionalTemplate = templateRepository.getEntityManager()
                .createQuery(jpql, ReportTemplate.class)
                .setParameters(params)
                .getSingleResult();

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

        Optional<ReportTemplate> optionalTemplate = templateRepository.getEntityManager()
                .createQuery(jpql, ReportTemplate.class)
                .setParameters(params)
                .getSingleResult();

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
    public ResponseEntity<ReportTemplate> rollbackTemplate(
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

        Optional<ReportTemplate> optionalTemplate = templateRepository.getEntityManager()
                .createQuery(jpql, ReportTemplate.class)
                .setParameters(params)
                .getSingleResult();

        if (optionalTemplate.isPresent()) {
            ReportTemplate template = optionalTemplate.get();

            // Find the version to rollback to
            String rollbackJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
            Map<String, Object> rollbackParams = new java.util.HashMap<>();
            rollbackParams.put("templateId", template.getId());
            rollbackParams.put("version", version);

            List<ReportTemplateVersion> versions = templateRepository.getEntityManager()
                    .createQuery(rollbackJpql, ReportTemplateVersion.class)
                    .setParameters(rollbackParams)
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
            Optional<ReportTemplate> templateOpt = templateRepository.getEntityManager()
                    .createQuery(jpql, ReportTemplate.class)
                    .setParameters(params)
                    .getSingleResult();

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                // Now get versions
                String versionsJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId ORDER BY v.versionNumber DESC";
                Map<String, Object> versionsParams = new java.util.HashMap<>();
                versionsParams.put("templateId", templateId);

                List<ReportTemplateVersion> versions = templateRepository.getEntityManager()
                        .createQuery(versionsJpql, ReportTemplateVersion.class)
                        .setParameters(versionsParams)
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

            Optional<ReportTemplate> templateOpt = templateRepository.getEntityManager()
                    .createQuery(jpql, ReportTemplate.class)
                    .setParameters(params)
                    .getSingleResult();

            if (templateOpt.isPresent()) {
                UUID templateId = templateOpt.get().getId();

                String versionJpql = "SELECT v FROM ReportTemplateVersion v WHERE v.templateId = :templateId AND v.versionNumber = :version";
                Map<String, Object> versionParams = new java.util.HashMap<>();
                versionParams.put("templateId", templateId);
                versionParams.put("version", version);

                Optional<ReportTemplateVersion> versionOpt = templateRepository.getEntityManager()
                        .createQuery(versionJpql, ReportTemplateVersion.class)
                        .setParameters(versionParams)
                        .getSingleResult();

                return versionOpt.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
            }
        }

        return ResponseEntity.notFound().build();
    }
}