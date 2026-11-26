package com.example.fpvfleet.importing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

@Slf4j
public class ImportIdentityListener implements StepExecutionListener {

    public static final String IMPORT_USER = "csv-import";

    @Override
    public void beforeStep(StepExecution stepExecution) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                IMPORT_USER, "n/a", AuthorityUtils.createAuthorityList("ROLE_SYSTEM")));
        SecurityContextHolder.setContext(context);
        log.info("Імпорт {} стартував від імені {}", stepExecution.getJobExecutionId(), IMPORT_USER);
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        SecurityContextHolder.clearContext();
        log.info("Імпорт {} завершено: прочитано {}, записано {}, без змін {}, пропущено {}",
                stepExecution.getJobExecutionId(), stepExecution.getReadCount(), stepExecution.getWriteCount(),
                stepExecution.getFilterCount(), stepExecution.getSkipCount());
        return stepExecution.getExitStatus();
    }
}
