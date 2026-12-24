package io.github.novitanurmalasari.wallet.transaction;

import java.util.UUID;

import io.github.novitanurmalasari.wallet.idempotency.IdempotentExecutor;
import io.github.novitanurmalasari.wallet.transaction.TransactionDtos.TransactionResponse;
import io.github.novitanurmalasari.wallet.transaction.TransactionDtos.TransferRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Transactions")
class TransactionController {

    private final MoneyMovementService movements;
    private final IdempotentExecutor idempotency;

    TransactionController(MoneyMovementService movements, IdempotentExecutor idempotency) {
        this.movements = movements;
        this.idempotency = idempotency;
    }

    @PostMapping("/transfers")
    @Operation(summary = "Move money between two accounts with the same currency")
    ResponseEntity<TransactionResponse> transfer(@RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        return TransactionResponses.created(idempotency.execute(idempotencyKey, "POST /transfers", request,
                TransactionResponse.class,
                () -> TransactionResponse.from(movements.transfer(request.sourceAccountId(),
                        request.targetAccountId(), request.amount(), request.description()))));
    }

    @GetMapping("/transactions/{id}")
    @Operation(summary = "Get one transaction")
    TransactionResponse get(@PathVariable UUID id) {
        return TransactionResponse.from(movements.get(id));
    }
}
