package com.example.fpvfleet.idempotency;

import com.example.fpvfleet.common.api.ErrorResponse;
import com.example.fpvfleet.config.AuthenticatedUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";
    static final int MAX_KEY_LENGTH = 100;
    static final Set<String> PROTECTED_PATHS = Set.of("/api/v1/flight-logs");

    private final IdempotencyStore store;
    private final AuthenticatedUser authenticatedUser;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public IdempotencyFilter(IdempotencyStore store, AuthenticatedUser authenticatedUser, Clock clock) {
        this.store = store;
        this.authenticatedUser = authenticatedUser;
        this.clock = clock;
        this.jsonMapper = JsonMapper.builder().findAndAddModules().build();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !HttpMethod.POST.matches(request.getMethod())
                || !PROTECTED_PATHS.contains(request.getRequestURI())
                || request.getHeader(HEADER) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String key = request.getHeader(HEADER).trim();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            writeError(response, request, HttpStatus.BAD_REQUEST,
                    "Заголовок " + HEADER + " має містити від 1 до " + MAX_KEY_LENGTH + " символів");
            return;
        }
        String username = authenticatedUser.username();
        if (AuthenticatedUser.ANONYMOUS.equals(username)) {
            chain.doFilter(request, response);
            return;
        }

        CachedBodyRequest cachedRequest = new CachedBodyRequest(request);
        String requestHash = sha256(cachedRequest.getBody());

        Optional<StoredResponse> existing = store.find(username, key);
        if (existing.isPresent()) {
            respondToRepeat(existing.get(), requestHash, key, username, request, response);
            return;
        }
        if (!store.reserve(username, key, requestHash)) {
            writeError(response, request, HttpStatus.CONFLICT, "Запит з цим " + HEADER + " уже обробляється");
            return;
        }

        ContentCachingResponseWrapper cachedResponse = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(cachedRequest, cachedResponse);
        } catch (IOException | ServletException | RuntimeException e) {
            store.release(username, key);
            throw e;
        }
        int status = cachedResponse.getStatus();
        if (status >= 500) {
            store.release(username, key);
            log.info("IDEMPOTENCY {} ключ '{}': відповідь {} не збережено, повтор дозволено", username, key, status);
        } else {
            String body = new String(cachedResponse.getContentAsByteArray(), StandardCharsets.UTF_8);
            store.complete(username, key, status, cachedResponse.getContentType(), body);
            log.info("IDEMPOTENCY {} ключ '{}': збережено відповідь {}", username, key, status);
        }
        cachedResponse.copyBodyToResponse();
    }

    private void respondToRepeat(StoredResponse stored, String requestHash, String key, String username,
                                 HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!stored.requestHash().equals(requestHash)) {
            writeError(response, request, HttpStatus.UNPROCESSABLE_CONTENT,
                    HEADER + " уже використано з іншим тілом запиту");
            return;
        }
        if (!stored.completed()) {
            writeError(response, request, HttpStatus.CONFLICT, "Запит з цим " + HEADER + " ще обробляється");
            return;
        }
        log.info("IDEMPOTENCY {} ключ '{}': повернуто збережену відповідь {}", username, key, stored.status());
        response.setStatus(stored.status());
        response.setHeader(REPLAYED_HEADER, "true");
        if (stored.contentType() != null) {
            response.setContentType(stored.contentType());
        }
        if (stored.body() != null) {
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(stored.body());
        }
    }

    private void writeError(HttpServletResponse response, HttpServletRequest request, HttpStatus status, String message)
            throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(jsonMapper.writeValueAsString(ErrorResponse.of(
                status.value(), status.getReasonPhrase(), message, request.getRequestURI(), LocalDateTime.now(clock))));
    }

    static String sha256(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static byte[] readAll(HttpServletRequest request) throws IOException {
        return StreamUtils.copyToByteArray(request.getInputStream());
    }
}
