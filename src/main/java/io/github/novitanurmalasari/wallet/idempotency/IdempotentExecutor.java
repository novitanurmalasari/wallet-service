package io.github.novitanurmalasari.wallet.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs a request at most once per Idempotency-Key.
 *
 * <p>The key is inserted in the same database transaction as the money movement,
 * before the movement runs. A second request with the same key blocks on the
 * primary key until the first one commits, then finds the stored response and
 * returns it. If the first request fails, its transaction rolls back together
 * with the key, so the client can retry with the same key.
 */
@Component
public class IdempotentExecutor {

    static final int MAX_KEY_LENGTH = 100;

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    IdempotentExecutor(JdbcTemplate jdbc, ObjectMapper objectMapper, Clock clock) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /**
     * @param key          the client's Idempotency-Key header
     * @param scope        what the request does, e.g. "POST /transfers"; the same key
     *                     cannot be reused for another operation or another body
     * @param request      the request body
     * @param responseType type used to read a stored response back
     * @param action       the work to run when the key is new
     */
    @Transactional
    public <T> IdempotentResult<T> execute(String key, String scope, Object request, Class<T> responseType,
            Supplier<T> action) {
        validate(key);
        String requestHash = hash(scope + '\n' + toJson(request));

        int inserted = jdbc.update("""
                INSERT INTO idempotency_keys (idempotency_key, request_hash, created_at)
                VALUES (?, ?, ?)
                ON CONFLICT (idempotency_key) DO NOTHING
                """, key, requestHash, Timestamp.from(clock.instant()));
        if (inserted == 0) {
            return replay(key, requestHash, responseType);
        }

        T response = action.get();
        jdbc.update("UPDATE idempotency_keys SET response_body = ? WHERE idempotency_key = ?",
                toJson(response), key);
        return new IdempotentResult<>(response, false);
    }

    private <T> IdempotentResult<T> replay(String key, String requestHash, Class<T> responseType) {
        List<StoredResponse> stored = jdbc.query(
                "SELECT request_hash, response_body FROM idempotency_keys WHERE idempotency_key = ?",
                (rs, row) -> new StoredResponse(rs.getString("request_hash"), rs.getString("response_body")),
                key);
        StoredResponse previous = stored.getFirst();
        if (!previous.requestHash().equals(requestHash)) {
            throw new IdempotencyKeyReusedException();
        }
        try {
            return new IdempotentResult<>(objectMapper.readValue(previous.body(), responseType), true);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Stored response for an idempotency key cannot be read", e);
        }
    }

    private static void validate(String key) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY_LENGTH
                || !key.chars().allMatch(c -> c > 32 && c < 127)) {
            throw new InvalidIdempotencyKeyException();
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize " + value.getClass().getSimpleName(), e);
        }
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private record StoredResponse(String requestHash, String body) {
    }
}
