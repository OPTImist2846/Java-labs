package com.example.fpvfleet.repository;

import com.example.fpvfleet.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    List<Equipment> findAllByPilotId(Long pilotId);

    Optional<Equipment> findByPilotIdAndName(Long pilotId, String name);
}