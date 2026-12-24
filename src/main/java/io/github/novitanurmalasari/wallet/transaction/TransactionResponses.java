package io.github.novitanurmalasari.wallet.transaction;

import java.net.URI;

import io.github.novitanurmalasari.wallet.idempotency.IdempotentResult;
import io.github.novitanurmalasari.wallet.transaction.TransactionDtos.TransactionResponse;
import org.springframework.http.ResponseEntity;

public final class TransactionResponses {

    /** Response header that tells the client the body was replayed from an earlier request. */
    public static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private TransactionResponses() {
    }

    public static ResponseEntity<TransactionResponse> created(IdempotentResult<TransactionResponse> result) {
        return ResponseEntity.created(URI.create("/api/v1/transactions/" + result.body().id()))
                .header(REPLAYED_HEADER, String.valueOf(result.replayed()))
                .body(result.body());
    }
}
