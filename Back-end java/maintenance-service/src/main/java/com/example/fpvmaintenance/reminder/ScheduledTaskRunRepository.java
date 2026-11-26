package com.example.fpvmaintenance.reminder;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ScheduledTaskRunRepository extends JpaRepository<ScheduledTaskRun, Long> {

    List<ScheduledTaskRun> findAllByOrderByIdDesc(Pageable pageable);
}
