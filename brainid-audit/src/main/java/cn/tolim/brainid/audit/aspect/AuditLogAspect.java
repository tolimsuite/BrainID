package cn.tolim.brainid.audit.aspect;

import java.util.Map;

import cn.tolim.brainid.audit.annotation.AuditLog;
import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;

@Aspect
public class AuditLogAspect {

    private final AuditRecorder recorder;

    public AuditLogAspect(AuditRecorder recorder) {
        this.recorder = recorder;
    }

    @Around("@annotation(auditLog)")
    public Object recordOutcome(ProceedingJoinPoint joinPoint, AuditLog auditLog) throws Throwable {
        String code = auditLog.code();
        if (code.isBlank()) {
            throw new IllegalArgumentException(
                    "audit code must not be blank on " + joinPoint.getSignature().toShortString());
        }
        String targetType = auditLog.targetType().isBlank() ? null : auditLog.targetType();
        try {
            Object result = joinPoint.proceed();
            recorder.record(code, AuditOutcome.SUCCESS, targetType, null, Map.of());
            return result;
        } catch (Throwable failure) {
            recorder.record(code, AuditOutcome.FAILURE, targetType, null, Map.of());
            throw failure;
        }
    }
}