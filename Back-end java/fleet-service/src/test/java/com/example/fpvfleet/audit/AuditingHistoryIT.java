package com.example.fpvfleet.audit;

import com.example.fpvfleet.config.TimeConfig;
import com.example.fpvfleet.entity.Equipment;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.exception.ResourceNotFoundException;
import com.example.fpvfleet.repository.EquipmentRepository;
import com.example.fpvfleet.repository.PilotRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({AuditingConfig.class, TimeConfig.class, HistoryService.class})
class AuditingHistoryIT {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @Autowired
    private PilotRepository pilotRepository;

    @Autowired
    private EquipmentRepository equipmentRepository;

    @Autowired
    private HistoryService historyService;

    @BeforeEach
    void setUp() {
        equipmentRepository.deleteAll();
        pilotRepository.deleteAll();
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void auditFields_areFilledFromSecurityContextAndSystemFallback() {
        Pilot created = pilotRepository.save(pilot("audit_ace"));
        assertThat(created.getCreatedBy()).isEqualTo(CurrentAuditor.SYSTEM);
        assertThat(created.getCreatedAt()).isNotNull();

        login("admin");
        Pilot loaded = pilotRepository.findById(created.getId()).orElseThrow();
        loaded.setRole("ADMIN");
        Pilot updated = pilotRepository.save(loaded);

        assertThat(updated.getCreatedBy()).isEqualTo(CurrentAuditor.SYSTEM);
        assertThat(updated.getUpdatedBy()).isEqualTo("admin");
        assertThat(updated.getUpdatedAt()).isNotNull();
    }

    @Test
    void history_containsEveryRevisionWithAuthorAndSnapshot() {
        login("admin");
        Pilot owner = pilotRepository.save(pilot("history_ace"));
        Equipment equipment = equipmentRepository.save(
                Equipment.builder().name("TX16S").type("RADIO").pilot(owner).build());
        login("pilot");
        equipment.setType("RADIO_ELRS");
        equipmentRepository.save(equipment);
        equipmentRepository.delete(equipment);

        List<RevisionDto> history = historyService.getHistory("equipment", equipment.getId());

        assertThat(history).extracting(RevisionDto::type).containsExactly("ADD", "MOD", "DEL");
        assertThat(history).extracting(RevisionDto::author).containsExactly("admin", "pilot", "pilot");
        assertThat(history.get(0).snapshot()).containsEntry("type", "RADIO").containsEntry("createdBy", "admin");
        assertThat(history.get(1).snapshot()).containsEntry("type", "RADIO_ELRS");
        assertThat(history.get(1).revision()).isGreaterThan(history.get(0).revision());
        assertThat(historyService.getHistory("pilots", owner.getId())).hasSize(1);
    }

    @Test
    void history_unknownEntityOrId_isRejected() {
        assertThatThrownBy(() -> historyService.getHistory("pilots", 999_999L))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> historyService.getHistory("rockets", 1L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Pilot pilot(String username) {
        return Pilot.builder().username(username).email(username + "@fpv.local").role("PILOT").build();
    }

    private static void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                username, "n/a", AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
    }
}
