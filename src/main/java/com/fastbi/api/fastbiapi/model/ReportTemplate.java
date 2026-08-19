package com.fastbi.api.fastbiapi.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "report_templates")
public class ReportTemplate {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "name", nullable = false, unique = true, length = 200)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "scope", nullable = false, length = 50)
    private String scope; // "platform" or "organization"

    @Column(name = "template_content", columnDefinition = "TEXT")
    private String templateContent;

    @Column(name = "version", nullable = false)
    private int version;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @Column(name = "organization_name", length = 100)
    private String organizationName;

    @Column(name = "parent_template_id")
    private UUID parentTemplateId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<ReportTemplateSection> sections = new HashSet<>();

    @OneToMany(mappedBy = "template", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<ReportTemplateVersion> versionsList = new HashSet<>();

    // Default constructor
    public ReportTemplate() {
        this.version = 1;
        this.isActive = true;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Constructor with fields
    public ReportTemplate(String name, String description, String scope, String templateContent) {
        this();
        this.name = name;
        this.description = description;
        this.scope = scope;
        this.templateContent = templateContent;
    }

    // Getters and Setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getScope() { return scope; }
    public void setScope(String scope) { this.scope = scope; }

    public String getTemplateContent() { return templateContent; }
    public void setTemplateContent(String templateContent) { this.templateContent = templateContent; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }

    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }

    public UUID getParentTemplateId() { return parentTemplateId; }
    public void setParentTemplateId(UUID parentTemplateId) { this.parentTemplateId = parentTemplateId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }

    public Set<ReportTemplateSection> getSections() { return sections; }
    public void setSections(Set<ReportTemplateSection> sections) { this.sections = sections; }

    public Set<ReportTemplateVersion> getVersionsList() { return versionsList; }
    public void setVersionsList(Set<ReportTemplateVersion> versionsList) { this.versionsList = versionsList; }

    public void addSection(ReportTemplateSection section) {
        this.sections.add(section);
    }

    public void addVersion(ReportTemplateVersion version) {
        this.versionsList.add(version);
    }
}