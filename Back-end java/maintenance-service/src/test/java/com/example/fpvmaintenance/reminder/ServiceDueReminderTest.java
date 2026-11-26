package com.example.fpvmaintenance.reminder;

import com.example.fpvmaintenance.dto.MaintenanceStatusDto;
import com.example.fpvmaintenance.service.MaintenanceService;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

@ExtendWith(MockitoExtension.class)
class ServiceDueReminderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"), ZoneOffset.UTC);

    @Mock
    private MaintenanceService maintenanceService;

    @Mock
    private ScheduledTaskRunRepository runRepository;

    @Test
    void remindAboutServiceDue_recordsRunWithInstanceAndDueCount() {
        given(maintenanceService.findServiceDue()).willReturn(List.of(
                new MaintenanceStatusDto(1L, "Nazgul", 1L, "ACTIVE", 700, 650, 20, 0, true, null, null)));
        given(runRepository.save(any(ScheduledTaskRun.class))).willAnswer(invocation -> invocation.getArgument(0));

        ScheduledTaskRun run = service().remindAboutServiceDue();

        ArgumentCaptor<ScheduledTaskRun> saved = ArgumentCaptor.forClass(ScheduledTaskRun.class);
        then(runRepository).should().save(saved.capture());
        assertThat(saved.getValue()).isSameAs(run);
        assertThat(run.getTaskName()).isEqualTo(ServiceDueReminderService.TASK_NAME);
        assertThat(run.getInstanceId()).isEqualTo("maintenance-8082");
        assertThat(run.getDueDrones()).isEqualTo(1);
        assertThat(run.getStartedAt()).isEqualTo(LocalDateTime.of(2026, 11, 26, 10, 0));
    }

    @Test
    void recentRuns_validLimit_returnsNewestFirst() {
        ScheduledTaskRun run = ScheduledTaskRun.builder().id(5L).build();
        given(runRepository.findAllByOrderByIdDesc(any(Pageable.class))).willReturn(List.of(run));

        assertThat(service().recentRuns(10)).containsExactly(run);
    }

    @Test
    void recentRuns_invalidLimit_throws() {
        assertThatThrownBy(() -> service().recentRuns(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void task_delegatesToServiceOnce() {
        ServiceDueReminderService reminderService = org.mockito.Mockito.mock(ServiceDueReminderService.class);

        new ServiceDueReminderTask(reminderService).remind();

        then(reminderService).should().remindAboutServiceDue();
    }

    @Test
    void task_isScheduledFromConfigAndGuardedByShedLock() throws Exception {
        Method remind = ServiceDueReminderTask.class.getMethod("remind");

        Scheduled scheduled = remind.getAnnotation(Scheduled.class);
        SchedulerLock lock = remind.getAnnotation(SchedulerLock.class);

        assertThat(scheduled.cron()).isEqualTo("${maintenance.reminder.cron}");
        assertThat(lock.name()).isEqualTo(ServiceDueReminderService.TASK_NAME);
        assertThat(lock.lockAtMostFor()).isEqualTo("${maintenance.reminder.lock-at-most-for}");
        assertThat(lock.lockAtLeastFor()).isEqualTo("${maintenance.reminder.lock-at-least-for}");
        assertThat(SchedulingConfig.class.isAnnotationPresent(EnableSchedulerLock.class)).isTrue();
    }

    @Test
    void applicationYml_definesAllSchedulingNumbers() {
        YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
        yaml.setResources(new ClassPathResource("application.yml"));
        Properties properties = yaml.getObject();

        assertThat(properties).isNotNull();
        assertThat(properties.getProperty("maintenance.reminder.cron")).isEqualTo("*/20 * * * * *");
        assertThat(properties.getProperty("maintenance.reminder.lock-at-most-for")).isEqualTo("PT1M");
        assertThat(properties.getProperty("maintenance.reminder.lock-at-least-for")).isEqualTo("PT15S");
    }

    @Test
    void controller_returnsRecentRuns() {
        ServiceDueReminderService reminderService = org.mockito.Mockito.mock(ServiceDueReminderService.class);
        given(reminderService.recentRuns(5)).willReturn(List.of());

        assertThat(new ReminderRunController(reminderService).recentRuns(5).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void reminderProperties_blankInstanceId_usesDefault() {
        assertThat(new ReminderProperties(" ").instanceId()).isEqualTo("maintenance");
    }

    private ServiceDueReminderService service() {
        return new ServiceDueReminderService(maintenanceService, runRepository, new ReminderProperties("maintenance-8082"), CLOCK);
    }
}
