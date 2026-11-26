package com.example.fpvfleet.importing;

import com.example.fpvfleet.entity.Equipment;
import com.example.fpvfleet.repository.EquipmentRepository;
import com.example.fpvfleet.repository.PilotRepository;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.configuration.support.MapJobRegistry;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.launch.support.TaskExecutorJobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.file.FlatFileItemReader;
import org.springframework.batch.infrastructure.item.file.FlatFileParseException;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

@Configuration
@EnableConfigurationProperties(ImportProperties.class)
public class EquipmentImportJobConfig {

    public static final String JOB_NAME = "equipmentImportJob";
    public static final String FILE_PARAM = "file";
    public static final String CHECKSUM_PARAM = "checksum";
    public static final String RUN_PARAM = "run.id";

    @Bean
    public Job equipmentImportJob(JobRepository jobRepository, Step equipmentImportStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(equipmentImportStep).build();
    }

    @Bean
    public Step equipmentImportStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                                    FlatFileItemReader<EquipmentCsvRow> equipmentCsvReader,
                                    PilotRepository pilotRepository, EquipmentRepository equipmentRepository,
                                    ImportProperties properties) {
        ItemWriter<Equipment> writer = chunk -> equipmentRepository.saveAll(chunk.getItems());
        return new StepBuilder("equipmentImportStep", jobRepository)
                .<EquipmentCsvRow, Equipment>chunk(properties.chunkSize())
                .transactionManager(transactionManager)
                .reader(equipmentCsvReader)
                .processor(new EquipmentImportProcessor(pilotRepository, equipmentRepository))
                .writer(writer)
                .faultTolerant()
                .skip(FlatFileParseException.class, ImportValidationException.class)
                .skipLimit(properties.skipLimit())
                .skipListener(new ImportSkipLogger())
                .listener(new ImportIdentityListener())
                .build();
    }

    @Bean
    @StepScope
    public FlatFileItemReader<EquipmentCsvRow> equipmentCsvReader(
            @Value("#{jobParameters['" + FILE_PARAM + "']}") String file) {
        return new FlatFileItemReaderBuilder<EquipmentCsvRow>()
                .name("equipmentCsvReader")
                .resource(new FileSystemResource(Path.of(file)))
                .encoding(StandardCharsets.UTF_8.name())
                .linesToSkip(1)
                .strict(true)
                .lineMapper(new EquipmentLineMapper())
                .build();
    }

    @Bean
    @Qualifier("asyncJobOperator")
    public JobOperator asyncJobOperator(JobRepository jobRepository) throws Exception {
        TaskExecutorJobOperator operator = new TaskExecutorJobOperator();
        operator.setJobRepository(jobRepository);
        operator.setJobRegistry(new MapJobRegistry());
        SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor("csv-import-");
        executor.setConcurrencyLimit(2);
        operator.setTaskExecutor(executor);
        operator.afterPropertiesSet();
        return operator;
    }
}
