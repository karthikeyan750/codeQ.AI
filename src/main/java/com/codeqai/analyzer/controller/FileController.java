package com.codeqai.analyzer.controller;

import com.codeqai.analyzer.dto.FileReportDTO;
import com.codeqai.analyzer.entity.AnalysisHistory;
import com.codeqai.analyzer.service.*;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin
public class FileController {

    private final FileAnalysisService analysisService;
    private final JvmStatsService     jvmStatsService;
    private final HistoryService      historyService;
    private final CompareService      compareService;
    private final ExcelExportService  excelService;

    public FileController(FileAnalysisService analysisService,
                          JvmStatsService jvmStatsService,
                          HistoryService historyService,
                          CompareService compareService,
                          ExcelExportService excelService) {
        this.analysisService = analysisService;
        this.jvmStatsService = jvmStatsService;
        this.historyService  = historyService;
        this.compareService  = compareService;
        this.excelService    = excelService;
    }

    @PostMapping("/upload")
    public ResponseEntity<FileReportDTO> upload(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) throw new RuntimeException("Please upload a file");
        FileReportDTO report = analysisService.analyzeProject(file);
        historyService.saveHistory(report);
        return ResponseEntity.ok(report);
    }

    @PostMapping("/delete")
    public ResponseEntity<Map<String, String>> deleteFiles(@RequestBody Map<String, List<String>> request) {
        List<String> files = request.get("files");
        if (files == null || files.isEmpty())
            return ResponseEntity.badRequest().body(Map.of("message", "No files selected"));
        Path basePath = analysisService.getCurrentProjectPath().normalize();
        for (String fileName : files) {
            try {
                Path filePath = basePath.resolve(fileName).normalize();
                if (!filePath.startsWith(basePath)) throw new RuntimeException("Invalid file path");
                Files.deleteIfExists(filePath);
            } catch (IOException e) {
                throw new RuntimeException("Failed to delete: " + fileName);
            }
        }
        return ResponseEntity.ok(Map.of("message", "Selected files deleted successfully!"));
    }

    @GetMapping("/reanalyze")
    public ResponseEntity<Map<String, Object>> reanalyze() {
        Map<String, Object> result = analysisService.reanalyzeProject();
        if (result.get("newReport") instanceof FileReportDTO dto) {
            historyService.saveHistory(dto);
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/file-content")
    public ResponseEntity<String> getFileContent(@RequestParam String path) {
        try {
            Path basePath = analysisService.getCurrentProjectPath().normalize();
            String cleaned = path.replace("\\", "/");
            String rootFolder = basePath.getFileName().toString();
            if (cleaned.startsWith(rootFolder)) cleaned = cleaned.substring(rootFolder.length());
            if (cleaned.startsWith("/"))        cleaned = cleaned.substring(1);
            Path filePath = basePath.resolve(cleaned).normalize();
            if (!filePath.startsWith(basePath)) return ResponseEntity.ok("Invalid file path");
            if (!Files.exists(filePath))         return ResponseEntity.ok("File not found");
            return ResponseEntity.ok(Files.readString(filePath));
        } catch (Exception e) {
            return ResponseEntity.ok("ERROR: " + e.getMessage());
        }
    }

    @GetMapping("/jvm-stats")
    public ResponseEntity<FileReportDTO> getJvmStats() {
        FileReportDTO dto = new FileReportDTO();
        jvmStatsService.populateJvmStats(dto);
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/history")
    public ResponseEntity<List<AnalysisHistory>> getHistory() {
        return ResponseEntity.ok(historyService.getHistory());
    }

    @GetMapping("/history/file")
    public ResponseEntity<List<AnalysisHistory>> getHistoryForFile(@RequestParam String fileName) {
        return ResponseEntity.ok(historyService.getHistoryForFile(fileName));
    }

    @DeleteMapping("/history/{id}")
    public ResponseEntity<Map<String, String>> deleteHistoryEntry(@PathVariable Long id) {
        historyService.deleteHistory(id);
        return ResponseEntity.ok(Map.of("message", "Deleted"));
    }

    @DeleteMapping("/history")
    public ResponseEntity<Map<String, String>> clearHistory() {
        historyService.clearAll();
        return ResponseEntity.ok(Map.of("message", "History cleared"));
    }

    @PostMapping("/compare")
    public ResponseEntity<Map<String, Object>> compareProjects(
            @RequestParam("fileA") MultipartFile fileA,
            @RequestParam("fileB") MultipartFile fileB) {
        return ResponseEntity.ok(compareService.compareTwoProjects(fileA, fileB));
    }

    @PostMapping("/export/excel")
    public ResponseEntity<byte[]> exportExcel(@RequestBody FileReportDTO dto) throws Exception {
        byte[] bytes = excelService.exportToExcel(dto);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"CodeQAI_Report_" + dto.getFileName() + ".xlsx\"")
            .contentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
            .body(bytes);
    }

    @GetMapping("/hello")
    public String hello() { return "CodeQ.AI Backend is running ✅"; }
}
