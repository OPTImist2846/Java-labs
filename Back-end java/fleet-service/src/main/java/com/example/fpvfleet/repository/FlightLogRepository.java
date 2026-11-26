package com.example.fpvfleet.repository;

import com.example.fpvfleet.entity.FlightLog;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface FlightLogRepository extends JpaRepository<FlightLog, Long> {
    List<FlightLog> findAllByPilotId(Long pilotId);

    @Query("""
            select f from FlightLog f left join fetch f.drone
            where f.pilot.id = :pilotId and f.flightDate >= :from and f.flightDate < :to
            order by f.flightDate, f.id
            """)
    List<FlightLog> findForStatement(@Param("pilotId") Long pilotId,
                                     @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select f from FlightLog f join fetch f.pilot left join fetch f.drone where f.id > :afterId order by f.id")
    List<FlightLog> findPageAfter(@Param("afterId") Long afterId, Limit limit);

    @Query("""
            select new com.example.fpvfleet.repository.PilotFlightTotals(f.pilot.id, count(f), coalesce(sum(f.durationMinutes), 0))
            from FlightLog f
            where f.flightDate >= :from and f.flightDate < :to
            group by f.pilot.id
            """)
    List<PilotFlightTotals> sumByPilotBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
