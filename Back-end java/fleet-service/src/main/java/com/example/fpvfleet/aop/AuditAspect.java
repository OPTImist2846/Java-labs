package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.entity.AuditEntry;
import com.example.fpvfleet.repository.AuditEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

@Slf4j
@Aspect
@Component
@Order(AuditAspect.ORDER)
@RequiredArgsConstructor
public class AuditAspect {

    public static final int ORDER = 50;
    static final int MAX_DETAILS_LENGTH = 500;

    private final AuditEntryRepository auditEntryRepository;
    private final AuthenticatedUser authenticatedUser;
    private final Clock clock;

    @AfterReturning(pointcut = "@annotation(audited)", returning = "result")
    public void auditSuccess(JoinPoint joinPoint, Audited audited, Object result) {
        record(audited, resolveResourceId(result, joinPoint.getArgs()), AuditOutcome.SUCCESS, null);
    }

    @AfterThrowing(pointcut = "@annotation(audited)", throwing = "error")
    public void auditFailure(JoinPoint joinPoint, Audited audited, Throwable error) {
        String details = error.getClass().getSimpleName() + ": " + error.getMessage();
        record(audited, resolveResourceId(null, joinPoint.getArgs()), AuditOutcome.FAILURE, details);
    }

    static Long resolveResourceId(Object result, Object[] args) {
        if (result instanceof Identifiable identifiable && identifiable.getId() != null) {
            return identifiable.getId();
        }
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Long id) {
                    return id;
                }
            }
        }
        return null;
    }

    private void record(Audited audited, Long resourceId, AuditOutcome outcome, String details) {
        AuditEntry entry = AuditEntry.builder()
                .occurredAt(LocalDateTime.now(clock))
                .username(authenticatedUser.username())
                .action(audited.action().name())
                .resourceType(audited.resource())
                .resourceId(resourceId)
                .outcome(outcome.name())
                .details(truncate(details))
                .build();
        try {
            auditEntryRepository.save(entry);
            log.info("AUDIT {} {} {}#{} by {}", outcome, entry.getAction(), entry.getResourceType(),
                    resourceId, entry.getUsername());
        } catch (RuntimeException e) {
            log.error("Не вдалося записати подію аудиту {}", entry, e);
        }
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= MAX_DETAILS_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_DETAILS_LENGTH);
    }
}
