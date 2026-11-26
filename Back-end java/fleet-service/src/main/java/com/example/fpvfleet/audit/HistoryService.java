package com.example.fpvfleet.audit;

import com.example.fpvfleet.entity.Drone;
import com.example.fpvfleet.entity.Equipment;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class HistoryService {

    private final EntityManager entityManager;

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<RevisionDto> getHistory(String entityType, Long id) {
        Class<?> entityClass = switch (entityType) {
            case "pilots" -> Pilot.class;
            case "drones" -> Drone.class;
            case "equipment" -> Equipment.class;
            default -> throw new IllegalArgumentException(
                    "Невідомий тип сутності '" + entityType + "', очікується pilots, drones або equipment");
        };
        @SuppressWarnings("unchecked")
        List<Object[]> rows = AuditReaderFactory.get(entityManager).createQuery()
                .forRevisionsOfEntity(entityClass, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();
        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Історію для " + entityType + " з ID " + id + " не знайдено");
        }
        return rows.stream().map(this::toDto).toList();
    }

    private RevisionDto toDto(Object[] row) {
        FleetRevision revision = (FleetRevision) row[1];
        RevisionType type = (RevisionType) row[2];
        return new RevisionDto(
                revision.getId(),
                type.name(),
                revision.getUsername(),
                Instant.ofEpochMilli(revision.getTimestamp()),
                snapshot(row[0]));
    }

    static Map<String, Object> snapshot(Object entity) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (entity instanceof Pilot pilot) {
            values.put("id", pilot.getId());
            values.put("username", pilot.getUsername());
            values.put("email", pilot.getEmail());
            values.put("role", pilot.getRole());
            putCreated(values, pilot);
        } else if (entity instanceof Drone drone) {
            values.put("id", drone.getId());
            values.put("name", drone.getName());
            values.put("frameSize", drone.getFrameSize());
            values.put("pilotId", drone.getPilot() == null ? null : drone.getPilot().getId());
            putCreated(values, drone);
        } else if (entity instanceof Equipment equipment) {
            values.put("id", equipment.getId());
            values.put("name", equipment.getName());
            values.put("type", equipment.getType());
            values.put("pilotId", equipment.getPilot() == null ? null : equipment.getPilot().getId());
            putCreated(values, equipment);
        }
        return values;
    }

    private static void putCreated(Map<String, Object> values, Auditable auditable) {
        values.put("createdAt", auditable.getCreatedAt());
        values.put("createdBy", auditable.getCreatedBy());
    }
}
