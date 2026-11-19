package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.dto.PilotDto;
import com.example.fpvfleet.entity.AuditEntry;
import com.example.fpvfleet.repository.AuditEntryRepository;
import org.aspectj.lang.JoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.lang.annotation.Annotation;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class AuditAspectTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-19T10:15:30Z"), ZoneOffset.UTC);

    @Mock
    private AuditEntryRepository repository;

    @Mock
    private AuthenticatedUser authenticatedUser;

    @Mock
    private JoinPoint joinPoint;

    @Captor
    private ArgumentCaptor<AuditEntry> entryCaptor;

    private AuditAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new AuditAspect(repository, authenticatedUser, CLOCK);
    }

    @Test
    void auditSuccess_createReturnsDto_savesEntryWithIdFromResult() {
        PilotDto created = new PilotDto();
        created.setId(7L);
        given(joinPoint.getArgs()).willReturn(new Object[]{new PilotDto()});
        given(authenticatedUser.username()).willReturn("admin");

        aspect.auditSuccess(joinPoint, audited(AuditAction.CREATE, "Pilot"), created);

        then(repository).should().save(entryCaptor.capture());
        AuditEntry entry = entryCaptor.getValue();
        assertThat(entry.getUsername()).isEqualTo("admin");
        assertThat(entry.getAction()).isEqualTo("CREATE");
        assertThat(entry.getResourceType()).isEqualTo("Pilot");
        assertThat(entry.getResourceId()).isEqualTo(7L);
        assertThat(entry.getOutcome()).isEqualTo("SUCCESS");
        assertThat(entry.getDetails()).isNull();
        assertThat(entry.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 11, 19, 10, 15, 30));
    }

    @Test
    void auditSuccess_voidDelete_takesIdFromLongArgument() {
        given(joinPoint.getArgs()).willReturn(new Object[]{42L});
        given(authenticatedUser.username()).willReturn("admin");

        aspect.auditSuccess(joinPoint, audited(AuditAction.DELETE, "Drone"), null);

        then(repository).should().save(entryCaptor.capture());
        assertThat(entryCaptor.getValue().getResourceId()).isEqualTo(42L);
        assertThat(entryCaptor.getValue().getAction()).isEqualTo("DELETE");
    }

    @Test
    void auditFailure_accessDenied_savesFailureWithExceptionDetails() {
        given(joinPoint.getArgs()).willReturn(new Object[]{5L, new PilotDto()});
        given(authenticatedUser.username()).willReturn("pilot");

        aspect.auditFailure(joinPoint, audited(AuditAction.UPDATE, "Pilot"), new AccessDeniedException("Access Denied"));

        then(repository).should().save(entryCaptor.capture());
        AuditEntry entry = entryCaptor.getValue();
        assertThat(entry.getOutcome()).isEqualTo("FAILURE");
        assertThat(entry.getUsername()).isEqualTo("pilot");
        assertThat(entry.getResourceId()).isEqualTo(5L);
        assertThat(entry.getDetails()).isEqualTo("AccessDeniedException: Access Denied");
    }

    @Test
    void auditFailure_veryLongMessage_truncatesDetails() {
        given(joinPoint.getArgs()).willReturn(new Object[0]);
        given(authenticatedUser.username()).willReturn("admin");

        aspect.auditFailure(joinPoint, audited(AuditAction.CREATE, "FlightLog"), new IllegalArgumentException("x".repeat(1000)));

        then(repository).should().save(entryCaptor.capture());
        assertThat(entryCaptor.getValue().getDetails()).hasSize(AuditAspect.MAX_DETAILS_LENGTH);
        assertThat(entryCaptor.getValue().getResourceId()).isNull();
    }

    @Test
    void auditSuccess_repositoryFails_doesNotBreakBusinessCall() {
        given(joinPoint.getArgs()).willReturn(new Object[]{1L});
        given(authenticatedUser.username()).willReturn("admin");
        given(repository.save(any(AuditEntry.class))).willThrow(new IllegalStateException("db down"));

        assertThatCode(() -> aspect.auditSuccess(joinPoint, audited(AuditAction.DELETE, "Pilot"), null))
                .doesNotThrowAnyException();
    }

    @Test
    void resolveResourceId_resultWithoutId_fallsBackToLongArgument() {
        PilotDto withoutId = new PilotDto();

        Long id = AuditAspect.resolveResourceId(withoutId, new Object[]{"text", 9L});

        assertThat(id).isEqualTo(9L);
    }

    @Test
    void resolveResourceId_noIdAnywhere_returnsNull() {
        assertThat(AuditAspect.resolveResourceId("plain", null)).isNull();
    }

    private static Audited audited(AuditAction action, String resource) {
        return new Audited() {
            @Override
            public AuditAction action() {
                return action;
            }

            @Override
            public String resource() {
                return resource;
            }

            @Override
            public Class<? extends Annotation> annotationType() {
                return Audited.class;
            }
        };
    }
}
