package com.example.fpvfleet.messaging;

import com.example.fpvfleet.common.event.DroneRegisteredEvent;
import com.example.fpvfleet.common.event.FleetEvents;
import com.example.fpvfleet.dto.DroneDto;
import com.example.fpvfleet.entity.Pilot;
import com.example.fpvfleet.mapper.DroneMapperImpl;
import com.example.fpvfleet.repository.DroneRepository;
import com.example.fpvfleet.repository.PilotRepository;
import com.example.fpvfleet.service.DroneService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({DroneService.class, DroneMapperImpl.class, FleetEventRelay.class, PublishAfterCommitIT.FailingCaller.class})
class PublishAfterCommitIT {

    @Container
    @ServiceConnection
    static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4");

    @MockitoBean
    private AmqpTemplate amqpTemplate;

    @Autowired
    private DroneService droneService;

    @Autowired
    private FailingCaller failingCaller;

    @Autowired
    private PilotRepository pilotRepository;

    @Autowired
    private DroneRepository droneRepository;

    private Long pilotId;

    @BeforeEach
    void setUp() {
        droneRepository.deleteAll();
        pilotRepository.deleteAll();
        pilotId = pilotRepository.save(Pilot.builder()
                .username("relay_pilot").email("relay@fpv.local").role("PILOT").build()).getId();
    }

    @Test
    void createDrone_committed_publishesExactlyOneEventAfterCommit() {
        DroneDto created = droneService.createDrone(drone("Nazgul"));

        then(amqpTemplate).should(times(1)).convertAndSend(eq(FleetEvents.EXCHANGE), eq(FleetEvents.DRONE_REGISTERED),
                org.mockito.ArgumentMatchers.<Object>argThat(event -> event instanceof DroneRegisteredEvent registered
                        && registered.droneId().equals(created.getId())
                        && registered.droneName().equals("Nazgul")));
        assertThat(droneRepository.count()).isEqualTo(1);
    }

    @Test
    void createDrone_outerTransactionRolledBack_publishesNothing() {
        assertThatThrownBy(() -> failingCaller.createThenFail(drone("Ghost")))
                .isInstanceOf(IllegalStateException.class);

        then(amqpTemplate).should(never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
        assertThat(droneRepository.count()).isZero();
    }

    @Test
    void createDrone_unknownPilot_failsAndPublishesNothing() {
        DroneDto invalid = drone("Orphan");
        invalid.setPilotId(999_999L);

        assertThatThrownBy(() -> droneService.createDrone(invalid)).isInstanceOf(RuntimeException.class);

        then(amqpTemplate).should(never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    private DroneDto drone(String name) {
        DroneDto dto = new DroneDto();
        dto.setName(name);
        dto.setFrameSize("5 inch");
        dto.setPilotId(pilotId);
        return dto;
    }

    @TestConfiguration
    static class FailingCaller {

        @Autowired
        private DroneService droneService;

        @Transactional
        public void createThenFail(DroneDto dto) {
            droneService.createDrone(dto);
            throw new IllegalStateException("Помилка після створення дрона, транзакція відкочується");
        }

        @Bean
        java.time.Clock clock() {
            return java.time.Clock.systemUTC();
        }
    }
}
