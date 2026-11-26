package com.example.fpvfleet.importing;

import com.example.fpvfleet.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.StepExecution;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class EquipmentImportServiceTest {

    @TempDir
    Path directory;

    private final JobOperator operator = mock(JobOperator.class);
    private final JobRepository repository = mock(JobRepository.class);
    private final Job job = mock(Job.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-26T20:00:00Z"), ZoneOffset.UTC);
    private EquipmentImportService service;

    @BeforeEach
    void setUp() throws Exception {
        Files.writeString(directory.resolve("gear.csv"), "pilot_username,name,type\nace,TX16S,RADIO\n");
        service = new EquipmentImportService(operator, repository, job,
                new ImportProperties(directory.toString(), 5, 10), clock);
    }

    @Test
    void start_launchesJobWithChecksumIdentityAndReturnsId() throws Exception {
        JobExecution execution = mock(JobExecution.class);
        given(execution.getId()).willReturn(42L);
        given(operator.start(eq(job), any())).willReturn(execution);

        long id = service.start("gear.csv", false);

        ArgumentCaptor<JobParameters> captor = ArgumentCaptor.forClass(JobParameters.class);
        then(operator).should().start(eq(job), captor.capture());
        JobParameters parameters = captor.getValue();
        assertThat(id).isEqualTo(42L);
        assertThat(parameters.getString(EquipmentImportJobConfig.CHECKSUM_PARAM))
                .startsWith("gear.csv:").hasSize("gear.csv:".length() + 64);
        assertThat(parameters.getString(EquipmentImportJobConfig.FILE_PARAM)).endsWith("gear.csv");
        assertThat(parameters.getLong(EquipmentImportJobConfig.RUN_PARAM)).isNull();
        assertThat(parameters.getIdentifyingParameters()).hasSize(1);
    }

    @Test
    void force_addsRunIdSoANewInstanceStarts() throws Exception {
        JobExecution execution = mock(JobExecution.class);
        given(execution.getId()).willReturn(43L);
        given(operator.start(eq(job), any())).willReturn(execution);

        service.start("gear.csv", true);

        ArgumentCaptor<JobParameters> captor = ArgumentCaptor.forClass(JobParameters.class);
        then(operator).should().start(eq(job), captor.capture());
        assertThat(captor.getValue().getLong(EquipmentImportJobConfig.RUN_PARAM)).isEqualTo(clock.millis());
        assertThat(captor.getValue().getIdentifyingParameters()).hasSize(2);
    }

    @Test
    void sameContentImportedAgain_isConflict() throws Exception {
        given(operator.start(eq(job), any())).willThrow(new JobInstanceAlreadyCompleteException("done"));

        assertThatThrownBy(() -> service.start("gear.csv", false))
                .isInstanceOf(ImportConflictException.class)
                .hasMessageContaining("force=true");
    }

    @Test
    void runningImport_isConflictAndOtherErrorsAreServerErrors() throws Exception {
        given(operator.start(eq(job), any())).willThrow(new JobExecutionAlreadyRunningException("running"));
        assertThatThrownBy(() -> service.start("gear.csv", false))
                .isInstanceOf(ImportConflictException.class).hasMessageContaining("виконується");

        given(operator.start(eq(job), any())).willThrow(new JobRestartException("restart"));
        assertThatThrownBy(() -> service.start("gear.csv", false)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void pathTraversalAndBadNames_areRejected() {
        for (String name : List.of("../gear.csv", "..\\gear.csv", "/etc/passwd", "C:/x.csv", "gear.txt",
                "sub/gear.csv", ".hidden.csv", "")) {
            assertThatThrownBy(() -> service.start(name, false))
                    .as(name).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> service.start(null, false)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingFile_isNotFound() {
        assertThatThrownBy(() -> service.start("absent.csv", false)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void checksum_changesWithContent() throws Exception {
        Path file = directory.resolve("gear.csv");
        String before = EquipmentImportService.checksum(file);
        Files.writeString(file, "pilot_username,name,type\nace,TX16S,RADIO_ELRS\n");

        assertThat(EquipmentImportService.checksum(file)).isNotEqualTo(before).hasSize(64);
    }

    @Test
    void status_sumsStepCountersAndReportsFailure() {
        JobExecution execution = execution(EquipmentImportJobConfig.JOB_NAME);
        StepExecution step = mock(StepExecution.class);
        given(step.getReadCount()).willReturn(12L);
        given(step.getWriteCount()).willReturn(1L);
        given(step.getFilterCount()).willReturn(1L);
        given(step.getSkipCount()).willReturn(10L);
        given(step.getExitStatus()).willReturn(new ExitStatus("FAILED", "Skip limit exceeded\nstack"));
        given(execution.getStepExecutions()).willReturn(List.of(step));
        given(repository.getJobExecution(7L)).willReturn(execution);

        ImportStatusDto status = service.status(7L);

        assertThat(status.id()).isEqualTo(7L);
        assertThat(status.file()).isEqualTo("gear.csv");
        assertThat(status.status()).isEqualTo("FAILED");
        assertThat(status.readCount()).isEqualTo(12);
        assertThat(status.writeCount()).isEqualTo(1);
        assertThat(status.filterCount()).isEqualTo(1);
        assertThat(status.skipCount()).isEqualTo(10);
        assertThat(status.failures()).containsExactly("Skip limit exceeded");
    }

    @Test
    void status_ofUnknownOrForeignJob_isNotFound() {
        assertThatThrownBy(() -> service.status(1L)).isInstanceOf(ResourceNotFoundException.class);
        JobExecution foreign = execution("otherJob");
        given(repository.getJobExecution(2L)).willReturn(foreign);
        assertThatThrownBy(() -> service.status(2L)).isInstanceOf(ResourceNotFoundException.class);
    }

    private JobExecution execution(String jobName) {
        JobExecution execution = mock(JobExecution.class);
        JobInstance instance = mock(JobInstance.class);
        given(instance.getJobName()).willReturn(jobName);
        given(execution.getJobInstance()).willReturn(instance);
        given(execution.getId()).willReturn(7L);
        given(execution.getStatus()).willReturn(BatchStatus.FAILED);
        given(execution.getExitStatus()).willReturn(ExitStatus.FAILED);
        given(execution.getStartTime()).willReturn(LocalDateTime.of(2026, 11, 26, 21, 0));
        given(execution.getAllFailureExceptions()).willReturn(List.of());
        given(execution.getJobParameters()).willReturn(new JobParametersBuilder()
                .addString(EquipmentImportJobConfig.FILE_PARAM, directory.resolve("gear.csv").toString())
                .toJobParameters());
        return execution;
    }
}
