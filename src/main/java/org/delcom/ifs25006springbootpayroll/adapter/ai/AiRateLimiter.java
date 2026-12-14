package org.delcom.ifs25006springbootpayroll.adapter.ai;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pembatas laju panggilan AI per pengguna per jam serta pengelola saklar fitur dan kill switch Admin.
 */
public class AiRateLimiter {

    private final Clock clock;
    private final int maxPerHour;
    private final Map<Integer, Deque<Instant>> callsByUser = new ConcurrentHashMap<>();
    private final Map<String, Boolean> featureToggles = new ConcurrentHashMap<>();
    private volatile boolean killSwitch;

    public AiRateLimiter(Clock clock, int maxPerHour, String enabledFeaturesCsv) {
        this.clock = clock;
        this.maxPerHour = Math.max(1, maxPerHour);
        if (enabledFeaturesCsv != null && !enabledFeaturesCsv.isBlank()) {
            for (String raw : enabledFeaturesCsv.split(",")) {
                String code = raw.trim().toLowerCase();
                if (!code.isEmpty()) {
                    featureToggles.put(code, Boolean.TRUE);
                }
            }
        }
    }

    public synchronized void checkAndConsume(int userId, String featureCode) {
        if (killSwitch || !isFeatureEnabled(featureCode)) {
            throw new ValidationException("Fitur AI sedang dinonaktifkan oleh Administrator.");
        }
        Instant now = Instant.now(clock);
        Instant cutoff = now.minusSeconds(3600);
        Deque<Instant> timestamps = callsByUser.computeIfAbsent(userId, k -> new ArrayDeque<>());
        while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
            timestamps.pollFirst();
        }
        if (timestamps.size() >= maxPerHour) {
            throw new ValidationException("Batas pemakaian AI (" + maxPerHour + " panggilan/jam) telah tercapai.");
        }
        timestamps.addLast(now);
    }

    public boolean isFeatureEnabled(String featureCode) {
        if (killSwitch) {
            return false;
        }
        if (featureCode == null || featureCode.isBlank()) {
            return true;
        }
        return featureToggles.getOrDefault(featureCode.trim().toLowerCase(), Boolean.TRUE);
    }

    public void setFeatureEnabled(String featureCode, boolean enabled) {
        if (featureCode != null && !featureCode.isBlank()) {
            featureToggles.put(featureCode.trim().toLowerCase(), enabled);
        }
    }

    public Map<String, Boolean> featureTogglesSnapshot() {
        return new LinkedHashMap<>(featureToggles);
    }

    public boolean isKillSwitchActive() {
        return killSwitch;
    }

    public void setKillSwitch(boolean killSwitch) {
        this.killSwitch = killSwitch;
    }

    public int maxPerHour() {
        return maxPerHour;
    }
}
