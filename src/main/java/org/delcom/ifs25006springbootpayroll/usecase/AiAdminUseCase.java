package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.ai.AiMetricsTracker;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiRateLimiter;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AiFeedback;
import org.delcom.ifs25006springbootpayroll.domain.model.AiHealthStatus;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAiFeedbackRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Kontrol administratif Pusat Status AI, pengaktifan per fitur, kill switch darurat, dan umpan balik pengguna.
 */
public class AiAdminUseCase {

    public record AiAdminSnapshot(
            AiHealthStatus health,
            boolean killSwitch,
            int maxPerHour,
            int totalCalls,
            int failedCalls,
            long avgLatencyMs,
            long helpfulCount,
            long unhelpfulCount,
            Map<String, Boolean> featureToggles,
            List<AiFeedback> recentFeedback
    ) {
    }

    private final IAiGateway aiGateway;
    private final AiRateLimiter rateLimiter;
    private final AiMetricsTracker metricsTracker;
    private final IAiFeedbackRepository feedbackRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AiAdminUseCase(
            IAiGateway aiGateway,
            AiRateLimiter rateLimiter,
            AiMetricsTracker metricsTracker,
            IAiFeedbackRepository feedbackRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.aiGateway = aiGateway;
        this.rateLimiter = rateLimiter;
        this.metricsTracker = metricsTracker;
        this.feedbackRepository = feedbackRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public AiAdminSnapshot getStatus(User admin, boolean probeEndpoint) {
        UseCaseGuard.require(admin, Permission.MANAGE_USERS);
        AiHealthStatus base = probeEndpoint ? aiGateway.health() : aiGateway.statusSummary();
        AiHealthStatus health = rateLimiter.isKillSwitchActive()
                ? new AiHealthStatus(false, false, base.streamingSupported(), base.model(), base.latencyMs(),
                        "Kill Switch Darurat AI sedang AKTIF. Hapus centang di bawah untuk mengaktifkan AI.")
                : base;
        return new AiAdminSnapshot(
                health,
                rateLimiter.isKillSwitchActive(),
                rateLimiter.maxPerHour(),
                metricsTracker.totalCalls(),
                metricsTracker.failedCalls(),
                metricsTracker.averageLatencyMs(),
                feedbackRepository.countHelpful(true),
                feedbackRepository.countHelpful(false),
                rateLimiter.featureTogglesSnapshot(),
                feedbackRepository.findRecent(20)
        );
    }

    public void setFeatureEnabled(User admin, String featureCode, boolean enabled) {
        UseCaseGuard.require(admin, Permission.MANAGE_USERS);
        rateLimiter.setFeatureEnabled(featureCode, enabled);
        UseCaseGuard.audit(auditRepository, clock, admin, AuditAction.AI_ASSIST_USED,
                "AiConfig", featureCode, "Fitur AI " + featureCode + " -> " + (enabled ? "AKTIF" : "NONAKTIF"));
    }

    public void setKillSwitch(User admin, boolean active) {
        UseCaseGuard.require(admin, Permission.MANAGE_USERS);
        rateLimiter.setKillSwitch(active);
        UseCaseGuard.audit(auditRepository, clock, admin, AuditAction.AI_ASSIST_USED,
                "AiConfig", "killSwitch", "Kill switch AI -> " + (active ? "AKTIF" : "NONAKTIF"));
    }

    public AiFeedback submitFeedback(User actor, String featureCode, boolean helpful, String reason) {
        if (actor == null || featureCode == null || featureCode.isBlank()) {
            throw new ValidationException("Pengguna dan kode fitur umpan balik wajib diisi.");
        }
        String cleanReason = reason == null ? null : reason.trim();
        return feedbackRepository.save(new AiFeedback(
                0, actor.getId(), featureCode.trim(), helpful, cleanReason, LocalDateTime.now(clock)
        ));
    }
}
