package com.example.fpvfleet.maintenance;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpMaintenanceAdapterTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final Duration SHORT_TIMEOUT = Duration.ofMillis(300);
    private static final Duration SLOW_RESPONSE = Duration.ofSeconds(1);

    private HttpServer server;
    private MaintenanceClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/internal/v1/maintenance/drones/1", exchange -> respond(exchange, 200, """
                {"droneId":1,"droneName":"Nazgul","pilotId":3,"state":"ACTIVE","totalFlightMinutes":120,
                 "minutesSinceService":90,"flightsSinceService":4,"minutesUntilService":510,"serviceDue":false,
                 "lastServicedAt":"2026-11-01T10:00:00","registeredAt":"2026-10-01T10:00:00"}"""));
        server.createContext("/internal/v1/maintenance/drones/1/airworthiness", exchange -> respond(exchange, 200,
                "{\"droneId\":1,\"airworthy\":true,\"reason\":\"Придатний до польоту\"}"));
        server.createContext("/internal/v1/maintenance/service-due", exchange -> respond(exchange, 200, """
                [{"droneId":5,"droneName":"Whoop","state":"ACTIVE","totalFlightMinutes":700,"minutesSinceService":650,
                  "flightsSinceService":20,"minutesUntilService":0,"serviceDue":true,"lastServicedAt":null}]"""));
        server.createContext("/internal/v1/maintenance/drones/404", exchange -> respond(exchange, 404,
                "{\"status\":404,\"message\":\"не знайдено\"}"));
        server.createContext("/internal/v1/maintenance/drones/500", exchange -> respond(exchange, 500,
                "{\"status\":500}"));
        server.createContext("/internal/v1/maintenance/drones/777", exchange -> {
            sleep(SLOW_RESPONSE);
            respond(exchange, 200, "{}");
        });
        server.start();
        client = MaintenanceClientConfig.httpClient(new MaintenanceClientProperties.Http(
                "http://localhost:" + server.getAddress().getPort(), TIMEOUT, TIMEOUT));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void findStatus_ok_mapsResponse() {
        MaintenanceSummary summary = client.findStatus(1L);

        assertThat(summary.droneId()).isEqualTo(1L);
        assertThat(summary.droneName()).isEqualTo("Nazgul");
        assertThat(summary.minutesSinceService()).isEqualTo(90L);
        assertThat(summary.minutesUntilService()).isEqualTo(510L);
        assertThat(summary.serviceDue()).isFalse();
        assertThat(summary.lastServicedAt()).isEqualTo("2026-11-01T10:00:00");
    }

    @Test
    void check_ok_mapsVerdict() {
        AirworthinessVerdict verdict = client.check(1L);

        assertThat(verdict.airworthy()).isTrue();
        assertThat(verdict.reason()).isEqualTo("Придатний до польоту");
    }

    @Test
    void findDueForService_ok_mapsList() {
        List<MaintenanceSummary> due = client.findDueForService();

        assertThat(due).singleElement().satisfies(summary -> {
            assertThat(summary.droneId()).isEqualTo(5L);
            assertThat(summary.serviceDue()).isTrue();
        });
    }

    @Test
    void findStatus_404_isTranslatedToNotFound() {
        assertThatThrownBy(() -> client.findStatus(404L))
                .isInstanceOf(MaintenanceDataNotFoundException.class)
                .hasMessageContaining("404");
    }

    @Test
    void findStatus_5xx_isTranslatedToUnavailable() {
        assertThatThrownBy(() -> client.findStatus(500L))
                .isInstanceOf(MaintenanceUnavailableException.class);
    }

    @Test
    void findStatus_slowerThanReadTimeout_isTranslatedToUnavailable() {
        MaintenanceClient impatient = MaintenanceClientConfig.httpClient(new MaintenanceClientProperties.Http(
                "http://localhost:" + server.getAddress().getPort(), SHORT_TIMEOUT, SHORT_TIMEOUT));
        long started = System.nanoTime();

        assertThatThrownBy(() -> impatient.findStatus(777L))
                .isInstanceOf(MaintenanceUnavailableException.class);

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(SLOW_RESPONSE);
    }

    @Test
    void findStatus_connectionRefused_isTranslatedToUnavailable() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        MaintenanceClient unreachable = MaintenanceClientConfig.httpClient(new MaintenanceClientProperties.Http(
                "http://localhost:" + closedPort, TIMEOUT, TIMEOUT));

        assertThatThrownBy(() -> unreachable.findStatus(1L))
                .isInstanceOf(MaintenanceUnavailableException.class)
                .hasMessageContaining("HTTP");
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
