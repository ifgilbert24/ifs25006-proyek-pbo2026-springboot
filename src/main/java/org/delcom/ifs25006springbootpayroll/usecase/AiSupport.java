package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.adapter.ai.AiMetricsTracker;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiRateLimiter;
import org.delcom.ifs25006springbootpayroll.adapter.ai.AiResponseCache;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Employee;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AiRequest;
import org.delcom.ifs25006springbootpayroll.domain.model.AiResponse;
import org.delcom.ifs25006springbootpayroll.domain.model.EmployeeFilter;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IEmployeeRepository;
import org.delcom.ifs25006springbootpayroll.domain.service.AiNumberVerifier;
import org.delcom.ifs25006springbootpayroll.domain.service.AiPromptSanitizer;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Orkestrator bersama untuk pembatasan laju, sanitasi PII, cache, verifikasi angka, metrik, dan audit AI.
 */
public class AiSupport {

    public record AiCallResult(String content, boolean numbersVerified, List<String> unverifiedNumbers) {
    }

    private final IAiGateway aiGateway;
    private final AiRateLimiter rateLimiter;
    private final AiResponseCache responseCache;
    private final AiMetricsTracker metricsTracker;
    private final IEmployeeRepository employeeRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AiSupport(
            IAiGateway aiGateway,
            AiRateLimiter rateLimiter,
            AiResponseCache responseCache,
            AiMetricsTracker metricsTracker,
            IEmployeeRepository employeeRepository,
            IAuditRepository auditRepository,
            Clock clock
    ) {
        this.aiGateway = aiGateway;
        this.rateLimiter = rateLimiter;
        this.responseCache = responseCache;
        this.metricsTracker = metricsTracker;
        this.employeeRepository = employeeRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public boolean isAvailable() {
        return aiGateway.isEnabled() && !rateLimiter.isKillSwitchActive();
    }

    public String sanitize(String raw) {
        Map<String, String> names = new HashMap<>();
        for (Employee emp : employeeRepository.search(new EmployeeFilter(null, null, null), 0, 500)) {
            names.put(emp.getFullName(), emp.getEmployeeNo());
        }
        return AiPromptSanitizer.sanitize(raw, names);
    }

    public AiCallResult callCached(
            User actor,
            String featureCode,
            String systemPrompt,
            String rawContext,
            boolean jsonMode,
            String entityType,
            String entityId,
            String auditNote
    ) {
        rateLimiter.checkAndConsume(actor.getId(), featureCode);
        String cleanContext = sanitize(rawContext);
        String key = AiResponseCache.cacheKey(featureCode, systemPrompt + "\n" + cleanContext);
        String cached = responseCache.get(key).orElse(null);
        if (cached != null) {
            AiNumberVerifier.VerificationResult ver = AiNumberVerifier.verify(cached, cleanContext);
            UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                    entityType, entityId, featureCode + ": " + auditNote + " (cache)");
            return new AiCallResult(cached, ver.verified(), ver.unverifiedNumbers());
        }
        AiResponse resp = executeComplete(featureCode, AiRequest.single(systemPrompt, cleanContext, featureCode), jsonMode);
        responseCache.put(key, resp.content());
        AiNumberVerifier.VerificationResult ver = AiNumberVerifier.verify(resp.content(), cleanContext);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                entityType, entityId, formatAudit(featureCode, auditNote, resp));
        return new AiCallResult(resp.content(), ver.verified(), ver.unverifiedNumbers());
    }

    public AiCallResult streamCall(
            User actor,
            String featureCode,
            String systemPrompt,
            String rawContext,
            String entityType,
            String entityId,
            String auditNote,
            Consumer<String> onToken
    ) {
        rateLimiter.checkAndConsume(actor.getId(), featureCode);
        String cleanContext = sanitize(rawContext);
        AiRequest req = AiRequest.single(systemPrompt, cleanContext, featureCode);
        AiResponse resp;
        try {
            resp = aiGateway.stream(req, onToken);
            metricsTracker.recordSuccess(featureCode, resp.latencyMs());
        } catch (ValidationException ex) {
            metricsTracker.recordFailure();
            throw ex;
        }
        AiNumberVerifier.VerificationResult ver = AiNumberVerifier.verify(resp.content(), cleanContext);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.AI_ASSIST_USED,
                entityType, entityId, formatAudit(featureCode, auditNote, resp));
        return new AiCallResult(resp.content(), ver.verified(), ver.unverifiedNumbers());
    }

    private AiResponse executeComplete(String featureCode, AiRequest baseReq, boolean jsonMode) {
        AiRequest req = new AiRequest(baseReq.messages(), baseReq.temperature(), baseReq.maxTokens(), featureCode, jsonMode);
        try {
            AiResponse resp = aiGateway.complete(req);
            metricsTracker.recordSuccess(featureCode, resp.latencyMs());
            return resp;
        } catch (ValidationException ex) {
            metricsTracker.recordFailure();
            throw ex;
        }
    }

    private static String formatAudit(String featureCode, String auditNote, AiResponse resp) {
        return featureCode + ": " + auditNote
                + " (token=" + (resp.promptTokens() + resp.completionTokens())
                + ", latensi=" + resp.latencyMs() + "ms)";
    }
}
