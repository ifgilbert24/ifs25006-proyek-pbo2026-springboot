package org.delcom.ifs25006springbootpayroll.adapter.ai;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pencatat metrik pemakaian AI di memori untuk dipantau Admin pada Pusat Status AI.
 */
public class AiMetricsTracker {

    private final AtomicInteger totalCalls = new AtomicInteger();
    private final AtomicInteger failedCalls = new AtomicInteger();
    private final AtomicLong totalLatencyMs = new AtomicLong();
    private final Map<String, AtomicInteger> callsByFeature = new ConcurrentHashMap<>();

    public void recordSuccess(String featureCode, long latencyMs) {
        totalCalls.incrementAndGet();
        totalLatencyMs.addAndGet(Math.max(0L, latencyMs));
        callsByFeature.computeIfAbsent(featureCode == null ? "unknown" : featureCode, k -> new AtomicInteger()).incrementAndGet();
    }

    public void recordFailure() {
        totalCalls.incrementAndGet();
        failedCalls.incrementAndGet();
    }

    public int totalCalls() {
        return totalCalls.get();
    }

    public int failedCalls() {
        return failedCalls.get();
    }

    public long averageLatencyMs() {
        int success = totalCalls.get() - failedCalls.get();
        return success <= 0 ? 0L : totalLatencyMs.get() / success;
    }

    public int callsForFeature(String featureCode) {
        AtomicInteger count = callsByFeature.get(featureCode);
        return count == null ? 0 : count.get();
    }
}
