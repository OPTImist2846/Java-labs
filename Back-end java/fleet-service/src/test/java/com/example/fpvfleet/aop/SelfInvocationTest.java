package com.example.fpvfleet.aop;

import com.example.fpvfleet.config.AuthenticatedUser;
import com.example.fpvfleet.dto.FlightLogDto;
import com.example.fpvfleet.entity.FlightLog;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.RateLimitExceededException;
import com.example.fpvfleet.mapper.FlightLogMapper;
import com.example.fpvfleet.repository.AuditEntryRepository;
import com.example.fpvfleet.repository.DroneRepository;
import com.example.fpvfleet.repository.FlightLogRepository;
import com.example.fpvfleet.repository.PilotRepository;
import com.example.fpvfleet.service.FlightLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.aop.support.AopUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SelfInvocationTest {

    @Mock
    private FlightLogRepository flightLogRepository;

    @Mock
    private PilotRepository pilotRepository;

    @Mock
    private DroneRepository droneRepository;

    @Mock
    private AuditEntryRepository auditEntryRepository;

    @Mock
    private AuthenticatedUser authenticatedUser;

    private FlightLogService proxy;

    @BeforeEach
    void setUp() {
        given(authenticatedUser.username()).willReturn("pilot");
        given(pilotRepository.findById(1L)).willReturn(Optional.of(Pilot.builder().id(1L).username("pilot").build()));
        given(flightLogRepository.save(any(FlightLog.class))).willAnswer(invocation -> invocation.getArgument(0));

        MutableClock clock = new MutableClock(Instant.parse("2026-11-19T10:00:00Z"));
        FlightLogMapper mapper = Mappers.getMapper(FlightLogMapper.class);
        FlightLogService target = new FlightLogService(flightLogRepository, pilotRepository, droneRepository, mapper, event -> { },
                droneId -> new com.example.fpvfleet.maintenance.AirworthinessVerdict(droneId, true, "ok"));

        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAspect(new AuditAspect(auditEntryRepository, authenticatedUser, clock));
        factory.addAspect(new RateLimitAspect(authenticatedUser, clock));
        proxy = factory.getProxy();
    }

    @Test
    void proxy_isAopProxyAroundFlightLogService() {
        assertThat(AopUtils.isAopProxy(proxy)).isTrue();
    }

    @Test
    void externalCall_createLogThroughProxy_isAuditedForEveryCall() {
        proxy.createLog(validLog());
        proxy.createLog(validLog());

        then(auditEntryRepository).should(times(2)).save(any());
    }

    @Test
    void externalCall_createLogOverLimit_isRejectedAndAuditedAsFailure() {
        createThroughProxy(5);

        assertThatThrownBy(() -> proxy.createLog(validLog()))
                .isInstanceOf(RateLimitExceededException.class);

        then(flightLogRepository).should(times(5)).save(any());
        then(auditEntryRepository).should(times(6)).save(any());
    }

    @Test
    void selfInvocation_createLogsCallsThisCreateLog_bypassesAuditAndRateLimitSilently() {
        List<FlightLogDto> batch = Collections.nCopies(8, validLog());

        List<FlightLogDto> created = proxy.createLogs(batch);

        assertThat(created).hasSize(8);
        then(flightLogRepository).should(times(8)).save(any());
        then(auditEntryRepository).should(never()).save(any());
    }

    @Test
    void selfInvocation_afterLimitIsExhausted_batchStillCreatesLogs() {
        createThroughProxy(5);
        assertThatThrownBy(() -> proxy.createLog(validLog())).isInstanceOf(RateLimitExceededException.class);

        List<FlightLogDto> created = proxy.createLogs(List.of(validLog(), validLog()));

        assertThat(created).hasSize(2);
        then(flightLogRepository).should(times(7)).save(any());
    }

    private void createThroughProxy(int times) {
        for (int i = 0; i < times; i++) {
            proxy.createLog(validLog());
        }
    }

    private static FlightLogDto validLog() {
        FlightLogDto dto = new FlightLogDto();
        dto.setPilotId(1L);
        dto.setEnvironment("OUTDOOR");
        dto.setDurationMinutes(10);
        dto.setFlightDate(LocalDateTime.of(2026, 11, 19, 9, 0));
        return dto;
    }
}
