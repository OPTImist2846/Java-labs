package com.example.fpvfleet.idempotency;

import com.example.fpvfleet.config.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class IdempotencyFilterTest {

    private static final String BODY = "{\"pilotId\":1,\"durationMinutes\":20}";

    private final InMemoryStore store = new InMemoryStore();
    private final IdempotencyFilter filter = new IdempotencyFilter(store, new AuthenticatedUser(), Clock.systemUTC());
    private final AtomicInteger created = new AtomicInteger();

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void firstRequest_isProcessedAndResponseStored() throws Exception {
        login("pilot");

        MockHttpServletResponse response = post("key-1", BODY, creating(201));

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString()).contains("\"id\":1");
        assertThat(created.get()).isEqualTo(1);
        assertThat(store.find("pilot", "key-1")).get().satisfies(stored -> {
            assertThat(stored.completed()).isTrue();
            assertThat(stored.status()).isEqualTo(201);
        });
    }

    @Test
    void repeatedKey_returnsStoredResponseWithoutCreatingAgain() throws Exception {
        login("pilot");
        MockHttpServletResponse first = post("key-1", BODY, creating(201));

        MockHttpServletResponse second = post("key-1", BODY, creating(201));

        assertThat(created.get()).isEqualTo(1);
        assertThat(second.getStatus()).isEqualTo(201);
        assertThat(second.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(second.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
    }

    @Test
    void sameKeyFromDifferentUsers_areSeparateRequests() throws Exception {
        login("pilot");
        post("shared", BODY, creating(201));
        login("admin");

        MockHttpServletResponse response = post("shared", BODY, creating(201));

        assertThat(created.get()).isEqualTo(2);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isNull();
        assertThat(response.getContentAsString()).contains("\"id\":2");
    }

    @Test
    void serverError_isNotStoredSoClientCanRetry() throws Exception {
        login("pilot");
        MockHttpServletResponse failed = post("key-1", BODY, creating(503));

        MockHttpServletResponse retried = post("key-1", BODY, creating(201));

        assertThat(failed.getStatus()).isEqualTo(503);
        assertThat(retried.getStatus()).isEqualTo(201);
        assertThat(retried.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isNull();
        assertThat(created.get()).isEqualTo(2);
    }

    @Test
    void clientError_isStoredAndReplayed() throws Exception {
        login("pilot");
        post("key-1", BODY, creating(409));

        MockHttpServletResponse replay = post("key-1", BODY, creating(201));

        assertThat(replay.getStatus()).isEqualTo(409);
        assertThat(replay.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
        assertThat(created.get()).isEqualTo(1);
    }

    @Test
    void requestWithoutHeader_isProcessedNormallyEveryTime() throws Exception {
        login("pilot");

        post(null, BODY, creating(201));
        post(null, BODY, creating(201));

        assertThat(created.get()).isEqualTo(2);
        assertThat(store.records).isEmpty();
    }

    @Test
    void sameKeyWithDifferentBody_isRejectedWith422() throws Exception {
        login("pilot");
        post("key-1", BODY, creating(201));

        MockHttpServletResponse response = post("key-1", "{\"pilotId\":1,\"durationMinutes\":99}", creating(201));

        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(created.get()).isEqualTo(1);
    }

    @Test
    void keyStillInProgress_isRejectedWith409() throws Exception {
        login("pilot");
        store.reserve("pilot", "key-1", IdempotencyFilter.sha256(BODY.getBytes(StandardCharsets.UTF_8)));

        MockHttpServletResponse response = post("key-1", BODY, creating(201));

        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(created.get()).isZero();
    }

    @Test
    void tooLongKey_isRejectedWith400() throws Exception {
        login("pilot");

        MockHttpServletResponse response = post("k".repeat(101), BODY, creating(201));

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(created.get()).isZero();
    }

    @Test
    void otherEndpoints_areNotAffected() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/drones");
        request.addHeader(IdempotencyFilter.HEADER, "key-1");

        assertThat(filter.shouldNotFilter(request)).isTrue();
    }

    private void login(String username) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                username, "n/a", AuthorityUtils.createAuthorityList("ROLE_PILOT")));
    }

    private MockHttpServletResponse post(String key, String body, FilterChain chain) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/flight-logs");
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        if (key != null) {
            request.addHeader(IdempotencyFilter.HEADER, key);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    private FilterChain creating(int status) {
        return (request, response) -> {
            request.getInputStream().readAllBytes();
            HttpServletResponse http = (HttpServletResponse) response;
            http.setStatus(status);
            http.setContentType("application/json");
            int invocation = created.incrementAndGet();
            if (status < 300) {
                http.getWriter().write("{\"id\":" + invocation + "}");
            } else {
                http.getWriter().write("{\"status\":" + status + "}");
            }
        };
    }

    static class InMemoryStore implements IdempotencyStore {

        final Map<String, StoredResponse> records = new HashMap<>();

        @Override
        public Optional<StoredResponse> find(String username, String key) {
            return Optional.ofNullable(records.get(username + "|" + key));
        }

        @Override
        public boolean reserve(String username, String key, String requestHash) {
            return records.putIfAbsent(username + "|" + key, new StoredResponse(requestHash, false, 0, null, null)) == null;
        }

        @Override
        public void complete(String username, String key, int status, String contentType, String body) {
            records.computeIfPresent(username + "|" + key,
                    (id, stored) -> new StoredResponse(stored.requestHash(), true, status, contentType, body));
        }

        @Override
        public void release(String username, String key) {
            records.remove(username + "|" + key);
        }
    }
}
