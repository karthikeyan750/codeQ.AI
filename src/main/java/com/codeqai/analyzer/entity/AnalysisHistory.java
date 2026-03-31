package com.codeqai.analyzer.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "analysis_history")
public class AnalysisHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String fileName;
    private int healthScore;
    private int totalPackages;
    private int usedPackages;
    private int unusedPackages;
    private int unusedPercentage;

    private int deadCodeCount;
    private int duplicateCount;
    private int complexMethodCount;
    private int codeSmellCount;
    private int unusedFileCount;

    // Penalty breakdown
    private int penaltyUnusedImports;
    private int penaltyDeadCode;
    private int penaltyComplexity;
    private int penaltyCodeSmells;
    private int penaltyDuplicates;

    private LocalDateTime analyzedAt;

    @PrePersist
    public void prePersist() {
        this.analyzedAt = LocalDateTime.now();
    }

    // ── Getters & Setters ─────────────────────────────────────────

    public Long getId() { return id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public int getHealthScore() { return healthScore; }
    public void setHealthScore(int healthScore) { this.healthScore = healthScore; }

    public int getTotalPackages() { return totalPackages; }
    public void setTotalPackages(int v) { this.totalPackages = v; }

    public int getUsedPackages() { return usedPackages; }
    public void setUsedPackages(int v) { this.usedPackages = v; }

    public int getUnusedPackages() { return unusedPackages; }
    public void setUnusedPackages(int v) { this.unusedPackages = v; }

    public int getUnusedPercentage() { return unusedPercentage; }
    public void setUnusedPercentage(int v) { this.unusedPercentage = v; }

    public int getDeadCodeCount() { return deadCodeCount; }
    public void setDeadCodeCount(int v) { this.deadCodeCount = v; }

    public int getDuplicateCount() { return duplicateCount; }
    public void setDuplicateCount(int v) { this.duplicateCount = v; }

    public int getComplexMethodCount() { return complexMethodCount; }
    public void setComplexMethodCount(int v) { this.complexMethodCount = v; }

    public int getCodeSmellCount() { return codeSmellCount; }
    public void setCodeSmellCount(int v) { this.codeSmellCount = v; }

    public int getUnusedFileCount() { return unusedFileCount; }
    public void setUnusedFileCount(int v) { this.unusedFileCount = v; }

    public int getPenaltyUnusedImports() { return penaltyUnusedImports; }
    public void setPenaltyUnusedImports(int v) { this.penaltyUnusedImports = v; }

    public int getPenaltyDeadCode() { return penaltyDeadCode; }
    public void setPenaltyDeadCode(int v) { this.penaltyDeadCode = v; }

    public int getPenaltyComplexity() { return penaltyComplexity; }
    public void setPenaltyComplexity(int v) { this.penaltyComplexity = v; }

    public int getPenaltyCodeSmells() { return penaltyCodeSmells; }
    public void setPenaltyCodeSmells(int v) { this.penaltyCodeSmells = v; }

    public int getPenaltyDuplicates() { return penaltyDuplicates; }
    public void setPenaltyDuplicates(int v) { this.penaltyDuplicates = v; }

    public LocalDateTime getAnalyzedAt() { return analyzedAt; }
    public void setAnalyzedAt(LocalDateTime v) { this.analyzedAt = v; }
}
