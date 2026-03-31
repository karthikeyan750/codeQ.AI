package com.codeqai.analyzer.service;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.*;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.codeqai.analyzer.dto.FileReportDTO;

@Service
public class FileAnalysisService {

    private final GeminiService geminiService;
    private final JvmStatsService jvmStatsService;

    private File currentExtractedFolder;
    private FileReportDTO lastReport;

    public FileAnalysisService(GeminiService geminiService, JvmStatsService jvmStatsService) {
        this.geminiService  = geminiService;
        this.jvmStatsService = jvmStatsService;
    }

    // ══════════════════════════════════════════════════════════════
    // PUBLIC API
    // ══════════════════════════════════════════════════════════════

    public Path getCurrentProjectPath() {
        if (currentExtractedFolder == null) throw new RuntimeException("No active project");
        return currentExtractedFolder.toPath();
    }

    public FileReportDTO analyzeProject(MultipartFile file) {
        try {
            File projectDir = new File(System.getProperty("java.io.tmpdir"),
                "codeqai_" + System.currentTimeMillis());
            projectDir.mkdirs();

            File zipFile = new File(projectDir, file.getOriginalFilename());
            file.transferTo(zipFile);

            File extractedFolder = new File(projectDir, "extracted");
            extractedFolder.mkdirs();
            unzipFile(zipFile, extractedFolder);

            this.currentExtractedFolder = extractedFolder;

            FileReportDTO report = performAnalysis(extractedFolder, file.getOriginalFilename());
            this.lastReport = report;
            return report;

        } catch (Exception e) {
            throw new RuntimeException("File processing failed: " + e.getMessage());
        }
    }

    public Map<String, Object> reanalyzeProject() {
        if (currentExtractedFolder == null) throw new RuntimeException("No project to reanalyze");

        FileReportDTO newReport = performAnalysis(currentExtractedFolder, "Reanalyzed Project");

        Map<String, Object> comparison = new LinkedHashMap<>();
        if (lastReport != null) {
            comparison.put("beforeHealth", lastReport.getHealthScore());
            comparison.put("afterHealth",  newReport.getHealthScore());
            comparison.put("improvement",  newReport.getHealthScore() - lastReport.getHealthScore());
        }
        comparison.put("newReport", newReport);
        this.lastReport = newReport;
        return comparison;
    }

    // ══════════════════════════════════════════════════════════════
    // CORE ANALYSIS PIPELINE
    // ══════════════════════════════════════════════════════════════

    private FileReportDTO performAnalysis(File folder, String fileName) {
        try {
            int overallTotal = 0, overallUsed = 0;
            List<String> allUnusedImports = new ArrayList<>();
            List<String> allUnusedFiles   = new ArrayList<>();
            Map<String, Map<String, Integer>> languageSummary = new LinkedHashMap<>();

            boolean hasJava   = Files.walk(folder.toPath()).anyMatch(p -> p.toString().endsWith(".java"));
            boolean hasPython = Files.walk(folder.toPath()).anyMatch(p -> p.toString().endsWith(".py"));

            if (hasJava) {
                Object[] result = analyzeJavaFiles(folder);
                int total = (int) result[0], used = (int) result[1];
                overallTotal += total; overallUsed += used;
                allUnusedImports.addAll((List<String>) result[2]);
                allUnusedFiles.addAll(findUnusedJavaFiles(folder));
                Map<String, Integer> stats = new LinkedHashMap<>();
                stats.put("total", total); stats.put("used", used); stats.put("unused", total - used);
                languageSummary.put("Java", stats);
            }

            if (hasPython) {
                Object[] result = analyzePythonFiles(folder);
                int total = (int) result[0], used = (int) result[1];
                overallTotal += total; overallUsed += used;
                allUnusedImports.addAll((List<String>) result[2]);
                allUnusedFiles.addAll(findUnusedPythonFiles(folder));
                Map<String, Integer> stats = new LinkedHashMap<>();
                stats.put("total", total); stats.put("used", used); stats.put("unused", total - used);
                languageSummary.put("Python", stats);
            }

            int overallUnused = overallTotal - overallUsed;
            int percent = overallTotal == 0 ? 0 : (overallUnused * 100) / overallTotal;

            // Run detectors BEFORE health score (score depends on their counts)
            List<String> smells        = detectLongMethods(folder);
            List<String> duplicates    = detectDuplicateCode(folder);
            List<String> complexMethods= detectCyclomaticComplexity(folder);
            List<String> deadCode      = detectDeadCode(folder);

            // ══════════════════════════════════════════════════════
            // MULTI-FACTOR HEALTH SCORE
            // ══════════════════════════════════════════════════════
            // Each factor contributes a penalty (0–100 scale).
            // Penalties are weighted so no single factor dominates.
            // Deleting files can only improve the score if the files
            // actually contained problems — not just by shrinking totals.
            //
            //  Factor                   Weight   Max penalty
            //  ─────────────────────────────────────────────
            //  Unused imports ratio       25%      25 pts
            //  Dead code methods          25%      25 pts
            //  High complexity methods    20%      20 pts
            //  Code smells (long methods) 15%      15 pts
            //  Duplicate code blocks      15%      15 pts
            // ══════════════════════════════════════════════════════

            // 1. Unused import penalty (0–25)
            int unusedPenalty = (int) Math.min(25, (percent / 100.0) * 25);

            // 2. Dead code penalty — each dead method costs ~3 pts, capped at 25
            int deadPenalty = (int) Math.min(25, deadCode.size() * 3);

            // 3. Complexity penalty — each complex method costs ~4 pts, capped at 20
            int complexPenalty = (int) Math.min(20, complexMethods.size() * 4);

            // 4. Code smell penalty — each long method costs ~3 pts, capped at 15
            int smellPenalty = (int) Math.min(15, smells.size() * 3);

            // 5. Duplicate penalty — each duplicate costs ~5 pts, capped at 15
            int dupPenalty = (int) Math.min(15, duplicates.size() * 5);

            int totalPenalty = unusedPenalty + deadPenalty + complexPenalty + smellPenalty + dupPenalty;
            int healthScore  = Math.max(0, 100 - totalPenalty);

            // 🤖 Gemini AI suggestions
            List<String> aiSuggestions = generateGeminiSuggestions(
                folder, deadCode.size(), complexMethods.size(), duplicates.size(), healthScore);

            FileReportDTO dto = new FileReportDTO();
            dto.setFileName(fileName);
            dto.setTotalPackages(overallTotal);
            dto.setUsedPackages(overallUsed);
            dto.setUnusedPackages(overallUnused);
            dto.setUnusedPercentage(percent);
            dto.setHealthScore(healthScore);
            dto.setPenaltyUnusedImports(unusedPenalty);
            dto.setPenaltyDeadCode(deadPenalty);
            dto.setPenaltyComplexity(complexPenalty);
            dto.setPenaltyCodeSmells(smellPenalty);
            dto.setPenaltyDuplicates(dupPenalty);
            dto.setUnusedImports(allUnusedImports);
            dto.setUnusedFiles(allUnusedFiles);
            dto.setProjectTree(buildTree(folder));
            dto.setLanguageSummary(languageSummary);
            dto.setCodeSmells(smells);
            dto.setDuplicateCodes(duplicates);
            dto.setHighComplexityMethods(complexMethods);
            dto.setDeadCodeMethods(deadCode);
            dto.setAiSuggestions(aiSuggestions);
            dto.setDependencyGraph(detectDependencies(folder));

            // 📊 Live JVM stats
            jvmStatsService.populateJvmStats(dto);

            return dto;

        } catch (Exception e) {
            throw new RuntimeException("Analysis failed: " + e.getMessage());
        }
    }

    // ══════════════════════════════════════════════════════════════
    // 🤖 GEMINI AI SUGGESTIONS
    // ══════════════════════════════════════════════════════════════

    private List<String> generateGeminiSuggestions(
            File root, int deadCount, int complexCount, int dupCount, int healthScore) throws IOException {

        List<String> all = new ArrayList<>();

        // 1. Per-file review (limit to 5 largest Java files to control API usage)
        List<File> javaFiles = Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".java"))
            .map(Path::toFile)
            .sorted(Comparator.comparingLong(File::length).reversed())
            .limit(5)
            .collect(Collectors.toList());

        for (File file : javaFiles) {
            String content = Files.readString(file.toPath());
            List<String> suggestions = geminiService.reviewFile(file.getName(), content);
            all.addAll(suggestions);
        }

        // 2. Project-level review
        int totalFiles = (int) Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".java")).count();

        List<String> projectSuggestions = geminiService.reviewProjectSummary(
            totalFiles, deadCount, complexCount, dupCount, healthScore);
        all.addAll(projectSuggestions);

        return all;
    }

    // ══════════════════════════════════════════════════════════════
    // PROJECT TREE
    // ══════════════════════════════════════════════════════════════

    private Map<String, Object> buildTree(File dir) {
        Map<String, Object> tree = new LinkedHashMap<>();
        File[] files = dir.listFiles();
        if (files == null) return tree;
        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File file : files) {
            tree.put(file.getName(), file.isDirectory() ? buildTree(file) : null);
        }
        return tree;
    }

    // ══════════════════════════════════════════════════════════════
    // JAVA IMPORT ANALYSIS
    // ══════════════════════════════════════════════════════════════

    private Object[] analyzeJavaFiles(File root) throws IOException {
        int total = 0, used = 0;
        List<String> unusedList = new ArrayList<>();

        List<File> javaFiles = Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".java"))
            .map(Path::toFile)
            .collect(Collectors.toList());

        for (File file : javaFiles) {
            List<String> lines = Files.readAllLines(file.toPath());
            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("import ") && !line.contains("org.springframework")) {
                    total++;
                    String fullImport = line.replace("import", "").replace(";", "").trim();
                    String simpleName = fullImport.substring(fullImport.lastIndexOf('.') + 1);
                    boolean isUsed = lines.stream()
                        .anyMatch(code -> !code.trim().startsWith("import ") && code.contains(simpleName));
                    if (isUsed) used++;
                    else unusedList.add(fullImport);
                }
            }
        }
        return new Object[]{total, used, unusedList};
    }

    // ══════════════════════════════════════════════════════════════
    // UNUSED JAVA FILES
    // ══════════════════════════════════════════════════════════════

    private List<String> findUnusedJavaFiles(File root) throws IOException {
        Map<String, String> classMap = new HashMap<>();
        Map<String, Path>   pathMap  = new HashMap<>();

        Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".java"))
            .forEach(p -> {
                try {
                    classMap.put(p.getFileName().toString(), Files.readString(p));
                    pathMap.put(p.getFileName().toString(), p);
                } catch (Exception ignored) {}
            });

        List<String> unused = new ArrayList<>();
        for (String fileName : classMap.keySet()) {
            String cls = fileName.replace(".java", "");
            boolean used = classMap.entrySet().stream()
                .filter(e -> !e.getKey().equals(fileName))
                .anyMatch(e -> e.getValue().contains(cls + " ")
                            || e.getValue().contains(cls + "(")
                            || e.getValue().contains(cls + "."));
            if (!used && !cls.equalsIgnoreCase("Application")
                      && !cls.toLowerCase().endsWith("application")) {
                unused.add(root.toPath().relativize(pathMap.get(fileName)).toString().replace("\\", "/"));
            }
        }
        return unused;
    }

    // ══════════════════════════════════════════════════════════════
    // PYTHON IMPORT ANALYSIS
    // ══════════════════════════════════════════════════════════════

    private Object[] analyzePythonFiles(File root) throws IOException {
        int total = 0, used = 0;
        List<String> unusedList = new ArrayList<>();

        List<File> pyFiles = Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".py"))
            .map(Path::toFile)
            .collect(Collectors.toList());

        for (File file : pyFiles) {
            List<String> lines = Files.readAllLines(file.toPath());
            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("import ") || line.startsWith("from ")) {
                    total++;
                    String module = line.startsWith("import ")
                        ? line.replace("import", "").trim()
                        : line.replace("from", "").split("import")[0].trim();
                    String simple = module.contains(".")
                        ? module.substring(module.lastIndexOf('.') + 1)
                        : module;
                    boolean isUsed = lines.stream()
                        .anyMatch(code -> !code.trim().startsWith("import")
                                       && !code.trim().startsWith("from")
                                       && code.contains(simple));
                    if (isUsed) used++;
                    else unusedList.add(module);
                }
            }
        }
        return new Object[]{total, used, unusedList};
    }

    private List<String> findUnusedPythonFiles(File root) throws IOException {
        Map<String, String> fileMap = new HashMap<>();
        Map<String, Path>   pathMap = new HashMap<>();

        Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".py"))
            .forEach(p -> {
                try {
                    fileMap.put(p.getFileName().toString(), Files.readString(p));
                    pathMap.put(p.getFileName().toString(), p);
                } catch (Exception ignored) {}
            });

        List<String> unused = new ArrayList<>();
        for (String fileName : fileMap.keySet()) {
            String module = fileName.replace(".py", "");
            boolean used = fileMap.entrySet().stream()
                .filter(e -> !e.getKey().equals(fileName))
                .anyMatch(e -> e.getValue().contains("import " + module)
                            || e.getValue().contains("from " + module));
            if (!used) {
                unused.add(root.toPath().relativize(pathMap.get(fileName)).toString().replace("\\", "/"));
            }
        }
        return unused;
    }

    // ══════════════════════════════════════════════════════════════
    // CODE SMELL — LONG METHODS
    // ══════════════════════════════════════════════════════════════

    private List<String> detectLongMethods(File root) throws IOException {
        List<String> smells = new ArrayList<>();

        for (File file : getJavaFiles(root)) {
            List<String> lines = Files.readAllLines(file.toPath());
            boolean inMethod = false;
            int startLine = 0, braceCount = 0;

            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (!inMethod && isMethodSignature(line)) {
                    inMethod = true; startLine = i;
                }
                if (inMethod) {
                    if (line.contains("{")) braceCount++;
                    if (line.contains("}")) braceCount--;
                    if (braceCount == 0) {
                        int length = i - startLine;
                        if (length > 40) {
                            smells.add(file.getName() + " → Long Method (" + length + " lines) at line " + (startLine + 1));
                        }
                        inMethod = false;
                    }
                }
            }
        }
        return smells;
    }

    // ══════════════════════════════════════════════════════════════
    // IMPROVED DUPLICATE CODE DETECTOR
    // Uses normalized method body hashing + similarity threshold
    // ══════════════════════════════════════════════════════════════

    private List<String> detectDuplicateCode(File root) throws IOException {

        List<String> duplicates = new ArrayList<>();

        // Map: normalizedBody → "ClassName.methodName"
        Map<String, String> methodIndex = new LinkedHashMap<>();

        for (File file : getJavaFiles(root)) {
            List<String> lines = Files.readAllLines(file.toPath());
            StringBuilder body = new StringBuilder();
            String methodLabel = "unknown";
            boolean inside = false;
            int braceCount = 0;

            for (String line : lines) {
                String trimmed = line.trim();

                if (!inside && isMethodSignature(trimmed)) {
                    inside = true;
                    body = new StringBuilder();
                    // Extract method name for label
                    methodLabel = extractMethodName(trimmed);
                }

                if (inside) {
                    // Normalize: remove whitespace, comments, string literals
                    String normalized = trimmed
                        .replaceAll("//.*", "")              // strip line comments
                        .replaceAll("\"[^\"]*\"", "\"STR\"") // normalize string literals
                        .replaceAll("\\d+", "NUM")            // normalize numbers
                        .replaceAll("\\s+", "");              // remove whitespace

                    body.append(normalized);

                    if (trimmed.contains("{")) braceCount++;
                    if (trimmed.contains("}")) braceCount--;

                    if (braceCount == 0 && body.length() > 0) {
                        String key = body.toString();
                        String label = file.getName() + "." + methodLabel + "()";

                        // Only flag if method body is non-trivial (> 80 chars normalized)
                        if (key.length() > 80) {
                            if (methodIndex.containsKey(key)) {
                                duplicates.add(label + " ↔ " + methodIndex.get(key) + " (exact duplicate)");
                            } else {
                                // Check for near-duplicates (>= 90% character overlap)
                                for (Map.Entry<String, String> entry : methodIndex.entrySet()) {
                                    if (similarityScore(key, entry.getKey()) >= 0.90) {
                                        duplicates.add(label + " ↔ " + entry.getValue() + " (near duplicate ~90%)");
                                        break;
                                    }
                                }
                                methodIndex.put(key, label);
                            }
                        }

                        inside = false;
                        body = new StringBuilder();
                    }
                }
            }
        }

        return duplicates;
    }

    /**
     * Simple similarity score: ratio of common characters to max length.
     * Fast enough for method-body strings.
     */
    private double similarityScore(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        int shorter = Math.min(a.length(), b.length());
        int longer  = Math.max(a.length(), b.length());
        int matches = 0;
        for (int i = 0; i < shorter; i++) {
            if (a.charAt(i) == b.charAt(i)) matches++;
        }
        return (double) matches / longer;
    }

    // ══════════════════════════════════════════════════════════════
    // IMPROVED DEAD CODE DETECTOR
    // Excludes: constructors, main(), @Override, Spring entry points
    // Checks across ALL source files (not just .java)
    // ══════════════════════════════════════════════════════════════

    private List<String> detectDeadCode(File root) throws IOException {

        List<String> deadMethods = new ArrayList<>();

        // Step 1 — collect all method definitions
        // Map: methodName → "FileName.java"
        Map<String, String> methodMap    = new LinkedHashMap<>();
        Map<String, String> annotationMap = new HashMap<>(); // methodName → annotation above it

        for (File file : getJavaFiles(root)) {
            List<String> lines = Files.readAllLines(file.toPath());
            String lastAnnotation = "";

            for (String line : lines) {
                String trimmed = line.trim();

                // Track annotations
                if (trimmed.startsWith("@")) {
                    lastAnnotation = trimmed;
                } else {
                    if (isMethodDefinition(trimmed)) {
                        String methodName = extractMethodName(trimmed);

                        // Skip: constructors (same name as file), main, common framework methods
                        String className = file.getName().replace(".java", "");
                        boolean isConstructor = methodName.equals(className);
                        boolean isMain        = methodName.equals("main");
                        boolean isOverride    = lastAnnotation.contains("@Override");
                        boolean isSpringHook  = lastAnnotation.contains("@Bean")
                                             || lastAnnotation.contains("@EventListener")
                                             || lastAnnotation.contains("@Scheduled")
                                             || lastAnnotation.contains("@PostConstruct");
                        boolean isCommonHook  = methodName.equals("toString")
                                             || methodName.equals("hashCode")
                                             || methodName.equals("equals")
                                             || methodName.equals("compareTo");

                        if (!isConstructor && !isMain && !isOverride
                                && !isSpringHook && !isCommonHook) {
                            methodMap.put(methodName, file.getName());
                            annotationMap.put(methodName, lastAnnotation);
                        }
                    }
                    lastAnnotation = ""; // reset after non-annotation line
                }
            }
        }

        // Step 2 — gather ALL source code into one big string for usage search
        StringBuilder allSource = new StringBuilder();
        Files.walk(root.toPath())
            .filter(p -> {
                String s = p.toString();
                return s.endsWith(".java") || s.endsWith(".xml")
                    || s.endsWith(".html") || s.endsWith(".js")
                    || s.endsWith(".properties");
            })
            .forEach(p -> {
                try { allSource.append(Files.readString(p)).append("\n"); }
                catch (Exception ignored) {}
            });

        String allCode = allSource.toString();

        // Step 3 — check usage
        for (Map.Entry<String, String> entry : methodMap.entrySet()) {
            String methodName = entry.getKey();
            String sourceFile = entry.getValue();

            // Count how many times methodName() appears in all code
            String callPattern = methodName + "(";
            int count = 0;
            int idx = 0;
            while ((idx = allCode.indexOf(callPattern, idx)) != -1) {
                count++;
                idx += callPattern.length();
            }

            // count == 1 means only the definition itself; 0 or 1 = dead
            if (count <= 1) {
                deadMethods.add(sourceFile + " → " + methodName + "() is never called");
            }
        }

        return deadMethods;
    }

    // ══════════════════════════════════════════════════════════════
    // CYCLOMATIC COMPLEXITY
    // ══════════════════════════════════════════════════════════════

    private List<String> detectCyclomaticComplexity(File root) throws IOException {
        List<String> complexMethods = new ArrayList<>();

        for (File file : getJavaFiles(root)) {
            List<String> lines = Files.readAllLines(file.toPath());
            int complexity = 1;
            String currentMethod = "Unknown";

            for (String line : lines) {
                line = line.trim();
                if (isMethodSignature(line)) {
                    currentMethod = extractMethodName(line);
                    complexity = 1;
                }
                if (line.contains("if(")    || line.contains("if ("))    complexity++;
                if (line.contains("for(")   || line.contains("for ("))   complexity++;
                if (line.contains("while(") || line.contains("while (")) complexity++;
                if (line.contains("case "))                               complexity++;
                if (line.contains("catch(") || line.contains("catch (")) complexity++;
                if (line.contains("&&") || line.contains("||"))          complexity++; // logical operators

                if (complexity > 10) {
                    complexMethods.add(file.getName() + " → " + currentMethod
                        + "() complexity=" + complexity + " (threshold: 10)");
                    complexity = 1; // reset to avoid re-reporting same method
                }
            }
        }
        return complexMethods;
    }

    // ══════════════════════════════════════════════════════════════
    // DEPENDENCY GRAPH
    // ══════════════════════════════════════════════════════════════

    private Map<String, List<String>> detectDependencies(File root) throws IOException {
        Map<String, List<String>> dependencies = new LinkedHashMap<>();
        List<File> javaFiles = getJavaFiles(root);
        List<String> classNames = javaFiles.stream()
            .map(f -> f.getName().replace(".java", ""))
            .collect(Collectors.toList());

        for (File file : javaFiles) {
            String className = file.getName().replace(".java", "");
            List<String> lines = Files.readAllLines(file.toPath());
            List<String> usedClasses = new ArrayList<>();

            for (String line : lines) {
                for (String c : classNames) {
                    if (!c.equals(className) && line.contains(c) && !usedClasses.contains(c)) {
                        usedClasses.add(c);
                    }
                }
            }
            dependencies.put(className, usedClasses);
        }
        return dependencies;
    }

    // ══════════════════════════════════════════════════════════════
    // HELPERS
    // ══════════════════════════════════════════════════════════════

    private List<File> getJavaFiles(File root) throws IOException {
        return Files.walk(root.toPath())
            .filter(p -> p.toString().endsWith(".java"))
            .map(Path::toFile)
            .collect(Collectors.toList());
    }

    private boolean isMethodSignature(String line) {
        return (line.startsWith("public") || line.startsWith("private") || line.startsWith("protected"))
            && line.contains("(") && line.contains(")");
    }

    private boolean isMethodDefinition(String line) {
        return isMethodSignature(line) && line.contains("{");
    }

    private String extractMethodName(String line) {
        try {
            String beforeParen = line.split("\\(")[0].trim();
            String[] tokens = beforeParen.split("\\s+");
            return tokens[tokens.length - 1];
        } catch (Exception e) {
            return "unknown";
        }
    }

    private void unzipFile(File zipFile, File destDir) throws IOException {
        byte[] buffer = new byte[4096];
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile)))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                File newFile = new File(destDir, entry.getName());
                if (entry.isDirectory()) {
                    newFile.mkdirs();
                } else {
                    new File(newFile.getParent()).mkdirs();
                    try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(newFile), buffer.length)) {
                        int len;
                        while ((len = zis.read(buffer)) > 0) bos.write(buffer, 0, len);
                    }
                }
                zis.closeEntry();
            }
        }
    }
}
