package com.codeqai.analyzer.repository;

import com.codeqai.analyzer.entity.AnalysisHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AnalysisHistoryRepository extends JpaRepository<AnalysisHistory, Long> {

    // Latest 20 analyses, newest first
    List<AnalysisHistory> findTop20ByOrderByAnalyzedAtDesc();

    // All analyses for a specific file
    List<AnalysisHistory> findByFileNameOrderByAnalyzedAtDesc(String fileName);
}
