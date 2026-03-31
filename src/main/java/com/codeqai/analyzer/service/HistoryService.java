package com.codeqai.analyzer.service;

import com.codeqai.analyzer.dto.FileReportDTO;
import com.codeqai.analyzer.entity.AnalysisHistory;
import com.codeqai.analyzer.repository.AnalysisHistoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class HistoryService {

    private final AnalysisHistoryRepository repo;

    public HistoryService(AnalysisHistoryRepository repo) {
        this.repo = repo;
    }

    // Save a completed analysis to DB
    public void saveHistory(FileReportDTO dto) {
        AnalysisHistory h = new AnalysisHistory();
        h.setFileName(dto.getFileName());
        h.setHealthScore(dto.getHealthScore());
        h.setTotalPackages(dto.getTotalPackages());
        h.setUsedPackages(dto.getUsedPackages());
        h.setUnusedPackages(dto.getUnusedPackages());
        h.setUnusedPercentage(dto.getUnusedPercentage());
        h.setDeadCodeCount(dto.getDeadCodeMethods()       != null ? dto.getDeadCodeMethods().size()       : 0);
        h.setDuplicateCount(dto.getDuplicateCodes()        != null ? dto.getDuplicateCodes().size()        : 0);
        h.setComplexMethodCount(dto.getHighComplexityMethods() != null ? dto.getHighComplexityMethods().size() : 0);
        h.setCodeSmellCount(dto.getCodeSmells()            != null ? dto.getCodeSmells().size()            : 0);
        h.setUnusedFileCount(dto.getUnusedFiles()          != null ? dto.getUnusedFiles().size()           : 0);
        h.setPenaltyUnusedImports(dto.getPenaltyUnusedImports());
        h.setPenaltyDeadCode(dto.getPenaltyDeadCode());
        h.setPenaltyComplexity(dto.getPenaltyComplexity());
        h.setPenaltyCodeSmells(dto.getPenaltyCodeSmells());
        h.setPenaltyDuplicates(dto.getPenaltyDuplicates());
        repo.save(h);
    }

    // Get latest 20 history records
    public List<AnalysisHistory> getHistory() {
        return repo.findTop20ByOrderByAnalyzedAtDesc();
    }

    // Get history for a specific file (for trend chart)
    public List<AnalysisHistory> getHistoryForFile(String fileName) {
        return repo.findByFileNameOrderByAnalyzedAtDesc(fileName);
    }

    // Delete one record
    public void deleteHistory(Long id) {
        repo.deleteById(id);
    }

    // Clear all history
    public void clearAll() {
        repo.deleteAll();
    }
}
