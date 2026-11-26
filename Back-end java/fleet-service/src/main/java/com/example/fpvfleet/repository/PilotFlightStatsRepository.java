package com.example.fpvfleet.repository;

import com.example.fpvfleet.entity.PilotFlightStats;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PilotFlightStatsRepository extends JpaRepository<PilotFlightStats, Long> {

    List<PilotFlightStats> findAllByPeriodDays(Integer periodDays);

    @Query("select s from PilotFlightStats s join fetch s.pilot order by s.periodDays, s.pilot.username")
    List<PilotFlightStats> findAllWithPilots();
}
