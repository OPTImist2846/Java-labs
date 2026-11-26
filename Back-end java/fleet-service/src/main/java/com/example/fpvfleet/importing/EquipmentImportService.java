package com.example.fpvfleet.importing;

import com.example.fpvfleet.exception.ResourceNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.InvalidJobParametersException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.JobRestartException;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

@Slf4j
@Service
public class EquipmentImportService {

    static final Pattern FILE_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,99}\\.csv");

    private final JobOperator jobOperator;
    private final JobRepository jobRepository;
    private final Job equipmentImportJob;
    private final Path importDirectory;
    private final Clock clock;

    public EquipmentImportService(@Qualifier("asyncJobOperator") JobOperator jobOperator,
                                  JobRepository jobRepository, Job equipmentImportJob,
                                  ImportProperties properties, Clock clock) {
        this.jobOperator = jobOperator;
        this.jobRepository = jobRepository;
        this.equipmentImportJob = equipmentImportJob;
        this.importDirectory = Path.of(properties.directory()).toAbsolutePath().normalize();
        this.clock = clock;
    }

    public long start(String fileName, boolean force) {
        Path file = resolve(fileName);
        JobParametersBuilder parameters = new JobParametersBuilder()
                .addString(EquipmentImportJobConfig.FILE_PARAM, file.toString(), false)
                .addString(EquipmentImportJobConfig.CHECKSUM_PARAM, fileName + ":" + checksum(file));
        if (force) {
            parameters.addLong(EquipmentImportJobConfig.RUN_PARAM, clock.millis());
        }
        JobParameters jobParameters = parameters.toJobParameters();
        try {
            JobExecution execution = jobOperator.start(equipmentImportJob, jobParameters);
            log.info("Імпорт файлу {} поставлено в чергу, id {}, force {}", fileName, execution.getId(), force);
            return execution.getId();
        } catch (JobInstanceAlreadyCompleteException e) {
            throw new ImportConflictException(
                    "Файл '" + fileName + "' з таким самим вмістом уже імпортовано, для повтору передайте force=true");
        } catch (JobExecutionAlreadyRunningException e) {
            throw new ImportConflictException("Імпорт файлу '" + fileName + "' уже виконується");
        } catch (JobRestartException | InvalidJobParametersException e) {
            throw new IllegalStateException("Не вдалося запустити імпорт: " + e.getMessage(), e);
        }
    }

    public ImportStatusDto status(long id) {
        JobExecution execution = jobRepository.getJobExecution(id);
        if (execution == null || !EquipmentImportJobConfig.JOB_NAME.equals(execution.getJobInstance().getJobName())) {
            throw new ResourceNotFoundException("Імпорт з ID " + id + " не знайдено");
        }
        long read = 0;
        long write = 0;
        long filter = 0;
        long skip = 0;
        List<String> failures = new ArrayList<>();
        execution.getAllFailureExceptions().forEach(error -> failures.add(error.getMessage()));
        for (StepExecution step : execution.getStepExecutions()) {
            String description = step.getExitStatus().getExitDescription();
            if (failures.isEmpty() && description != null && !description.isBlank()) {
                failures.add(description.lines().findFirst().orElse(description));
            }
            read += step.getReadCount();
            write += step.getWriteCount();
            filter += step.getFilterCount();
            skip += step.getSkipCount();
        }
        String file = execution.getJobParameters().getString(EquipmentImportJobConfig.FILE_PARAM);
        return new ImportStatusDto(
                execution.getId(),
                file == null ? null : Path.of(file).getFileName().toString(),
                execution.getStatus().name(),
                execution.getExitStatus().getExitCode(),
                execution.getStartTime(),
                execution.getEndTime(),
                read, write, filter, skip,
                List.copyOf(failures));
    }

    Path resolve(String fileName) {
        if (fileName == null || !FILE_NAME.matcher(fileName).matches()) {
            throw new IllegalArgumentException(
                    "Некоректне ім'я файлу: дозволені лише латинські літери, цифри, '.', '_', '-' і розширення .csv");
        }
        Path file = importDirectory.resolve(fileName).normalize();
        if (!file.getParent().equals(importDirectory)) {
            throw new IllegalArgumentException("Файл має лежати безпосередньо в каталозі імпорту");
        }
        if (!Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Файл '" + fileName + "' не знайдено в каталозі імпорту");
        }
        return file;
    }

    static String checksum(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
