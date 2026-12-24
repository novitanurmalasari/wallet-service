package io.github.novitanurmalasari.wallet.idempotency;

/**
 * @param body     the response of the request
 * @param replayed true when the body is the stored response of an earlier
 *                 request with the same key, and nothing was executed now
 */
public record IdempotentResult<T>(T body, boolean replayed) {
}
