package com.codeqai.analyzer.service;

import com.codeqai.analyzer.dto.FileReportDTO;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;

/**
 * JvmStatsService
 * ---------------
 * Collects LIVE JVM memory & runtime stats from the running Spring Boot process
 * using java.lang.management (no external library needed).
 *
 * Stats collected:
 *   - Heap Used / Max / Free (MB)
 *   - Heap Used %
 *   - Non-Heap Used (MB)  ← Metaspace, code cache, etc.
 *   - Available CPU cores
 *   - JVM uptime (seconds)
 *   - JVM vendor & version
 */
@Service
public class JvmStatsService {

    public void populateJvmStats(FileReportDTO dto) {

        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        RuntimeMXBean rtBean = ManagementFactory.getRuntimeMXBean();

        // ── Heap ──────────────────────────────────────────────────
        long heapUsed  = memBean.getHeapMemoryUsage().getUsed();
        long heapMax   = memBean.getHeapMemoryUsage().getMax();
        long heapFree  = heapMax - heapUsed;

        long heapUsedMB  = toMB(heapUsed);
        long heapMaxMB   = toMB(heapMax);
        long heapFreeMB  = toMB(heapFree);

        int heapPercent  = (heapMax > 0)
            ? (int) ((heapUsed * 100L) / heapMax)
            : 0;

        // ── Non-Heap (Metaspace + Code Cache) ─────────────────────
        long nonHeapUsed   = memBean.getNonHeapMemoryUsage().getUsed();
        long nonHeapUsedMB = toMB(nonHeapUsed);

        // ── CPU & Uptime ──────────────────────────────────────────
        int  cpuCores     = Runtime.getRuntime().availableProcessors();
        long uptimeMillis = rtBean.getUptime();
        long uptimeSecs   = uptimeMillis / 1000;

        // ── JVM Identity ──────────────────────────────────────────
        String vendor  = System.getProperty("java.vendor", "Unknown");
        String version = System.getProperty("java.version", "Unknown");

        // ── Populate DTO ──────────────────────────────────────────
        dto.setJvmHeapUsedMB(heapUsedMB);
        dto.setJvmHeapMaxMB(heapMaxMB);
        dto.setJvmHeapFreeMB(heapFreeMB);
        dto.setJvmHeapUsedPercent(heapPercent);
        dto.setJvmNonHeapUsedMB(nonHeapUsedMB);
        dto.setAvailableProcessors(cpuCores);
        dto.setJvmUptimeSeconds(uptimeSecs);
        dto.setJvmVendor(vendor);
        dto.setJvmVersion(version);
    }

    // ──────────────────────────────────────────────────────────────
    // HELPER
    // ──────────────────────────────────────────────────────────────

    private long toMB(long bytes) {
        return bytes / (1024 * 1024);
    }
}
