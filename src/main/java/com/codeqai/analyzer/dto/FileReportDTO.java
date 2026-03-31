package com.codeqai.analyzer.dto;

import java.util.List;
import java.util.Map;

public class FileReportDTO {

    // ── Basic Info ──────────────────────────────────────────────
    private Long id;
    private String fileName;

    // ── Import Stats ────────────────────────────────────────────
    private int totalPackages;
    private int usedPackages;
    private int unusedPackages;
    private int unusedPercentage;
    private int estimatedWasteKB;

    // ── Health ───────────────────────────────────────────────────
    private int healthScore;

    // ── Health Score Breakdown (penalty per factor) ───────────────
    private int penaltyUnusedImports;   // max 25
    private int penaltyDeadCode;        // max 25
    private int penaltyComplexity;      // max 20
    private int penaltyCodeSmells;      // max 15
    private int penaltyDuplicates;      // max 15

    // ── Code Analysis ────────────────────────────────────────────
    private List<String> unusedImports;
    private List<String> unusedFiles;
    private List<String> codeSmells;
    private List<String> duplicateCodes;
    private List<String> highComplexityMethods;
    private List<String> deadCodeMethods;

    // ── AI Suggestions (Gemini powered) ──────────────────────────
    private List<String> aiSuggestions;

    // ── Project Structure ─────────────────────────────────────────
    private Map<String, Object> projectTree;
    private Map<String, Map<String, Integer>> languageSummary;
    private Map<String, List<String>> dependencyGraph;

    // ── JVM Memory Stats (NEW) ────────────────────────────────────
    private long jvmHeapUsedMB;
    private long jvmHeapMaxMB;
    private long jvmHeapFreeMB;
    private int  jvmHeapUsedPercent;
    private long jvmNonHeapUsedMB;
    private int  availableProcessors;
    private long jvmUptimeSeconds;
    private String jvmVendor;
    private String jvmVersion;

    // ── Getters & Setters ─────────────────────────────────────────

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public int getTotalPackages() { return totalPackages; }
    public void setTotalPackages(int totalPackages) { this.totalPackages = totalPackages; }

    public int getUsedPackages() { return usedPackages; }
    public void setUsedPackages(int usedPackages) { this.usedPackages = usedPackages; }

    public int getUnusedPackages() { return unusedPackages; }
    public void setUnusedPackages(int unusedPackages) { this.unusedPackages = unusedPackages; }

    public int getUnusedPercentage() { return unusedPercentage; }
    public void setUnusedPercentage(int unusedPercentage) { this.unusedPercentage = unusedPercentage; }

    public int getEstimatedWasteKB() { return estimatedWasteKB; }
    public void setEstimatedWasteKB(int estimatedWasteKB) { this.estimatedWasteKB = estimatedWasteKB; }

    public int getHealthScore() { return healthScore; }
    public void setHealthScore(int healthScore) { this.healthScore = healthScore; }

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

    public List<String> getUnusedImports() { return unusedImports; }
    public void setUnusedImports(List<String> unusedImports) { this.unusedImports = unusedImports; }

    public List<String> getUnusedFiles() { return unusedFiles; }
    public void setUnusedFiles(List<String> unusedFiles) { this.unusedFiles = unusedFiles; }

    public List<String> getCodeSmells() { return codeSmells; }
    public void setCodeSmells(List<String> codeSmells) { this.codeSmells = codeSmells; }

    public List<String> getDuplicateCodes() { return duplicateCodes; }
    public void setDuplicateCodes(List<String> duplicateCodes) { this.duplicateCodes = duplicateCodes; }

    public List<String> getHighComplexityMethods() { return highComplexityMethods; }
    public void setHighComplexityMethods(List<String> highComplexityMethods) { this.highComplexityMethods = highComplexityMethods; }

    public List<String> getDeadCodeMethods() { return deadCodeMethods; }
    public void setDeadCodeMethods(List<String> deadCodeMethods) { this.deadCodeMethods = deadCodeMethods; }

    public List<String> getAiSuggestions() { return aiSuggestions; }
    public void setAiSuggestions(List<String> aiSuggestions) { this.aiSuggestions = aiSuggestions; }

    public Map<String, Object> getProjectTree() { return projectTree; }
    public void setProjectTree(Map<String, Object> projectTree) { this.projectTree = projectTree; }

    public Map<String, Map<String, Integer>> getLanguageSummary() { return languageSummary; }
    public void setLanguageSummary(Map<String, Map<String, Integer>> languageSummary) { this.languageSummary = languageSummary; }

    public Map<String, List<String>> getDependencyGraph() { return dependencyGraph; }
    public void setDependencyGraph(Map<String, List<String>> dependencyGraph) { this.dependencyGraph = dependencyGraph; }

    // JVM getters/setters
    public long getJvmHeapUsedMB() { return jvmHeapUsedMB; }
    public void setJvmHeapUsedMB(long jvmHeapUsedMB) { this.jvmHeapUsedMB = jvmHeapUsedMB; }

    public long getJvmHeapMaxMB() { return jvmHeapMaxMB; }
    public void setJvmHeapMaxMB(long jvmHeapMaxMB) { this.jvmHeapMaxMB = jvmHeapMaxMB; }

    public long getJvmHeapFreeMB() { return jvmHeapFreeMB; }
    public void setJvmHeapFreeMB(long jvmHeapFreeMB) { this.jvmHeapFreeMB = jvmHeapFreeMB; }

    public int getJvmHeapUsedPercent() { return jvmHeapUsedPercent; }
    public void setJvmHeapUsedPercent(int jvmHeapUsedPercent) { this.jvmHeapUsedPercent = jvmHeapUsedPercent; }

    public long getJvmNonHeapUsedMB() { return jvmNonHeapUsedMB; }
    public void setJvmNonHeapUsedMB(long jvmNonHeapUsedMB) { this.jvmNonHeapUsedMB = jvmNonHeapUsedMB; }

    public int getAvailableProcessors() { return availableProcessors; }
    public void setAvailableProcessors(int availableProcessors) { this.availableProcessors = availableProcessors; }

    public long getJvmUptimeSeconds() { return jvmUptimeSeconds; }
    public void setJvmUptimeSeconds(long jvmUptimeSeconds) { this.jvmUptimeSeconds = jvmUptimeSeconds; }

    public String getJvmVendor() { return jvmVendor; }
    public void setJvmVendor(String jvmVendor) { this.jvmVendor = jvmVendor; }

    public String getJvmVersion() { return jvmVersion; }
    public void setJvmVersion(String jvmVersion) { this.jvmVersion = jvmVersion; }
}
