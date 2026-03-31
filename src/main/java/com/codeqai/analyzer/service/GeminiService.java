package com.codeqai.analyzer.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * GeminiService
 * -------------
 * Calls Google Gemini 1.5 Flash API to get real AI-powered code review
 * suggestions for each Java file in the uploaded project.
 *
 * Setup:
 *   1. Get a FREE API key from https://aistudio.google.com/app/apikey
 *   2. Set gemini.api.key=YOUR_KEY in application.properties
 */
@Service
public class GeminiService {

    @Value("${gemini.api.key:NOT_SET}")
    private String apiKey;

    private static final String GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent?key=";

    /**
     * Sends a Java file's content to Gemini and gets back code review points.
     * Returns a list of suggestion strings like:
     *   "FileAnalysisService.java → Consider breaking performAnalysis() into smaller methods"
     */
    public List<String> reviewFile(String fileName, String fileContent) {

        List<String> suggestions = new ArrayList<>();

        if ("NOT_SET".equals(apiKey) || apiKey == null || apiKey.isBlank()) {
            suggestions.add("⚠️ Gemini API key not configured. Add gemini.api.key in application.properties");
            return suggestions;
        }

        // Truncate very large files to stay within token limits (keep first 3000 chars)
        String truncated = fileContent.length() > 3000
            ? fileContent.substring(0, 3000) + "\n... [truncated]"
            : fileContent;

        String prompt = """
            You are a senior Java code reviewer. Analyze the following Java code and give EXACTLY 3 to 5
            short, specific improvement suggestions. Each suggestion must be on a new line starting with "- ".
            Focus on: code quality, naming, complexity, best practices, potential bugs.
            Do NOT explain the code. Just give the bullet suggestions.
            
            File: %s
            
            ```java
            %s
            ```
            """.formatted(fileName, truncated);

        try {
            String requestBody = buildRequestBody(prompt);
            String response    = callGeminiAPI(requestBody);
            List<String> parsed = parseResponse(response, fileName);
            suggestions.addAll(parsed);

        } catch (Exception e) {
            suggestions.add(fileName + " → ⚠️ Gemini review failed: " + e.getMessage());
        }

        return suggestions;
    }

    /**
     * Reviews a short summary of the whole project (smells, complexity, dead code).
     * Returns overall architecture-level suggestions.
     */
    public List<String> reviewProjectSummary(
            int totalFiles,
            int deadCodeCount,
            int complexMethodCount,
            int duplicateCount,
            int healthScore) {

        List<String> suggestions = new ArrayList<>();

        if ("NOT_SET".equals(apiKey) || apiKey == null || apiKey.isBlank()) {
            return suggestions;
        }

        String prompt = """
            You are a senior software architect reviewing a Java project with these stats:
            - Total files: %d
            - Dead code methods: %d
            - High complexity methods: %d
            - Duplicate code blocks: %d
            - Overall health score: %d%%
            
            Give EXACTLY 3 concise project-level improvement recommendations.
            Each on a new line starting with "- ".
            """.formatted(totalFiles, deadCodeCount, complexMethodCount, duplicateCount, healthScore);

        try {
            String requestBody = buildRequestBody(prompt);
            String response    = callGeminiAPI(requestBody);
            List<String> parsed = parseResponse(response, "📊 Project Summary");
            suggestions.addAll(parsed);
        } catch (Exception e) {
            suggestions.add("📊 Project Summary → ⚠️ Gemini review failed: " + e.getMessage());
        }

        return suggestions;
    }

    // ──────────────────────────────────────────────────────────────
    // PRIVATE HELPERS
    // ──────────────────────────────────────────────────────────────

    private String buildRequestBody(String prompt) {
        // Escape special JSON characters
        String escaped = prompt
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");

        return """
            {
              "contents": [{
                "parts": [{ "text": "%s" }]
              }],
              "generationConfig": {
                "temperature": 0.3,
                "maxOutputTokens": 512
              }
            }
            """.formatted(escaped);
    }

    private String callGeminiAPI(String requestBody) throws IOException {

        URL url = new URL(GEMINI_URL + apiKey);

        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);
        conn.setConnectTimeout(10_000);
        conn.setReadTimeout(20_000);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(requestBody.getBytes(StandardCharsets.UTF_8));
        }

        int status = conn.getResponseCode();

        InputStream is = (status == 200)
            ? conn.getInputStream()
            : conn.getErrorStream();

        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }

        if (status != 200) {
            throw new IOException("Gemini API error " + status + ": " + sb);
        }

        return sb.toString();
    }

    private List<String> parseResponse(String jsonResponse, String fileName) {

        List<String> results = new ArrayList<>();

        // Extract text from: candidates[0].content.parts[0].text
        int textIdx = jsonResponse.indexOf("\"text\":");
        if (textIdx == -1) {
            results.add(fileName + " → Could not parse Gemini response");
            return results;
        }

        int start = jsonResponse.indexOf("\"", textIdx + 7) + 1;
        int end   = jsonResponse.lastIndexOf("\"");

        if (start >= end) {
            results.add(fileName + " → Empty Gemini response");
            return results;
        }

        String text = jsonResponse.substring(start, end)
            .replace("\\n", "\n")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\");

        // Split by lines and pick only bullet points
        for (String line : text.split("\n")) {
            line = line.trim();
            if (line.startsWith("- ") && line.length() > 3) {
                results.add(fileName + " → " + line.substring(2));
            }
        }

        if (results.isEmpty()) {
            // Fallback: return full text as one item
            results.add(fileName + " → " + text.trim());
        }

        return results;
    }
}
