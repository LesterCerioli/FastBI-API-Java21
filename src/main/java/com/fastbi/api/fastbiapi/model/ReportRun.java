package com.fastbi.api.fastbiapi.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "report_runs")
public class ReportRun {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "template_name", length = 200)
    private String templateName;

    @Column(name = "organization_name", nullable = false, length = 100)
    private String organizationName;

    @Column(name = "generated_by")
    private String generatedBy;

    @Column(name = "report_format")
    private String reportFormat;

    @Column(name = "output_path", length = 500)
    private String outputPath;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "usage_count")
    private int usageCount;

    @Column(name = "version")
    private int version;

    @Column(name = "parent_run_id")
    private UUID parentRunId;

    @OneToMany(mappedBy = "reportRun", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Set<ReportRunStage> stages = new HashSet<>();

    // Report state machine constants
    public static final String SCHEDULED = "SCHEDULED";
    public static final String QUEUED = "QUEUED";
    public static final String GENERATING = "GENERATING";
    public static final String REVIEW_PENDING = "REVIEW_PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String FORMATTING = "FORMATTING";
    public static final String EXPORTING = "EXPORTING";
    public static final String DISTRIBUTING = "DISTRIBUTING";
    public static final String DELIVERED = "DELIVERED";
    public static final String FAILED = "FAILED";
    public static final String RETRYING = "RETRYING";
    public static final String DEAD_LETTERED = "DEAD_LETTERED";

    // Valid transition matrix
    // SCHEDULED -> QUEUED -> GENERATING -> (REVIEW_PENDING -> APPROVED -> FORMATTING -> EXPORTING -> DISTRIBUTING -> DELIVERED)
    //               |-> FAILED -> RETRYING -> QUEUED
    //               |-> FAILED -> DEAD_LETTERED
    // REVIEW_PENDING -> REJECTED (not a state but transition)

    // Default constructor
    public ReportRun() {
        this.createdAt = LocalDateTime.now();
        this.status = SCHEDULED;
        this.version = 1;
        this.usageCount = 0;
    }

    // Constructor with fields
    public ReportRun(String organizationName, String templateName) {
        this();
        this.organizationName = organizationName;
        this.templateName = templateName;
    }

    // Getters and Setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getTemplateName() { return templateName; }
    public void setTemplateName(String templateName) { this.templateName = templateName; }

    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }

    public String getGeneratedBy() { return generatedBy; }
    public void setGeneratedBy(String generatedBy) { this.generatedBy = generatedBy; }

    public String getReportFormat() { return reportFormat; }
    public void setReportFormat(String reportFormat) { this.reportFormat = reportFormat; }

    public String getOutputPath() { return outputPath; }
    public void setOutputPath(String outputPath) { this.outputPath = outputPath; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public int getUsageCount() { return usageCount; }
    public void setUsageCount(int usageCount) { this.usageCount = usageCount; }

    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }

    public UUID getParentRunId() { return parentRunId; }
    public void setParentRunId(UUID parentRunId) { this.parentRunId = parentRunId; }

    public Set<ReportRunStage> getStages() { return stages; }
    public void setStages(Set<ReportRunStage> stages) { this.stages = stages; }

    public void addStage(ReportRunStage stage) {
        this.stages.add(stage);
    }

    public boolean canTransitionTo(String newStatus) {
        // Define valid transitions
        switch (this.status) {
            case SCHEDULED:
                return newStatus.equals(QUEUED);
            case QUEUED:
                return newStatus.equals(GENERATING) || newStatus.equals(FAILED);
            case GENERATING:
                return newStatus.equals(REVIEW_PENDING) || newStatus.equals(FAILED);
            case REVIEW_PENDING:
                return newStatus.equals(APPROVED) || newStatus.equals("REJECTED");
            case APPROVED:
                return newStatus.equals(FORMATTING);
            case FORMATTING:
                return newStatus.equals(EXPORTING);
            case EXPORTING:
                return newStatus.equals(DISTRIBUTING);
            case DISTRIBUTING:
                return newStatus.equals(DELIVERED);
            case FAILED:
                return newStatus.equals(RETRYING) || newStatus.equals(DEAD_LETTERED);
            case RETRYING:
                return newStatus.equals(GENERATING);
            case DEAD_LETTERED:
                return false;
            default:
                return false;
        }
    }

    public boolean isValidTransition(String newStatus) {
        return canTransitionTo(newStatus);
    }
}