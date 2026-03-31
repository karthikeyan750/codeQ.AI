package com.codeqai.analyzer.service;

import com.codeqai.analyzer.dto.FileReportDTO;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class CompareService {

    private final FileAnalysisService analysisService;

    public CompareService(FileAnalysisService analysisService) {
        this.analysisService = analysisService;
    }

    /**
     * Analyzes two uploaded ZIPs and returns a side-by-side comparison map.
     * The frontend renders this as a comparison table/chart.
     */
    public Map<String, Object> compareTwoProjects(MultipartFile fileA, MultipartFile fileB) {

        FileReportDTO reportA = analysisService.analyzeProject(fileA);
        FileReportDTO reportB = analysisService.analyzeProject(fileB);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("projectA", buildSummary(reportA));
        result.put("projectB", buildSummary(reportB));
        result.put("winner",   pickWinner(reportA, reportB));
        result.put("diff",     buildDiff(reportA, reportB));

        return result;
    }

    // ──────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────

    private Map<String, Object> buildSummary(FileReportDTO r) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("fileName",          r.getFileName());
        s.put("healthScore",       r.getHealthScore());
        s.put("unusedPercentage",  r.getUnusedPercentage());
        s.put("totalPackages",     r.getTotalPackages());
        s.put("unusedPackages",    r.getUnusedPackages());
        s.put("deadCodeCount",     safe(r.getDeadCodeMethods()));
        s.put("duplicateCount",    safe(r.getDuplicateCodes()));
        s.put("complexCount",      safe(r.getHighComplexityMethods()));
        s.put("smellCount",        safe(r.getCodeSmells()));
        s.put("unusedFileCount",   safe(r.getUnusedFiles()));
        s.put("aiSuggestions",     r.getAiSuggestions());

        // Penalty breakdown
        s.put("penaltyUnusedImports", r.getPenaltyUnusedImports());
        s.put("penaltyDeadCode",      r.getPenaltyDeadCode());
        s.put("penaltyComplexity",    r.getPenaltyComplexity());
        s.put("penaltyCodeSmells",    r.getPenaltyCodeSmells());
        s.put("penaltyDuplicates",    r.getPenaltyDuplicates());
        return s;
    }

    private Map<String, Object> buildDiff(FileReportDTO a, FileReportDTO b) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("healthScoreDiff",    b.getHealthScore()       - a.getHealthScore());
        d.put("deadCodeDiff",       safe(b.getDeadCodeMethods())  - safe(a.getDeadCodeMethods()));
        d.put("duplicateDiff",      safe(b.getDuplicateCodes())    - safe(a.getDuplicateCodes()));
        d.put("complexDiff",        safe(b.getHighComplexityMethods()) - safe(a.getHighComplexityMethods()));
        d.put("smellDiff",          safe(b.getCodeSmells())        - safe(a.getCodeSmells()));
        d.put("unusedImportsDiff",  b.getUnusedPackages()     - a.getUnusedPackages());
        return d;
    }

    private String pickWinner(FileReportDTO a, FileReportDTO b) {
        if (a.getHealthScore() > b.getHealthScore()) return a.getFileName();
        if (b.getHealthScore() > a.getHealthScore()) return b.getFileName();
        return "Tie";
    }

    private int safe(java.util.List<?> list) {
        return list == null ? 0 : list.size();
    }
}
