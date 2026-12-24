package io.github.novitanurmalasari.wallet.account;

import java.net.URI;
import java.util.UUID;

import io.github.novitanurmalasari.wallet.account.AccountDtos.AccountResponse;
import io.github.novitanurmalasari.wallet.account.AccountDtos.ChangeStatusRequest;
import io.github.novitanurmalasari.wallet.account.AccountDtos.CreateAccountRequest;
import io.github.novitanurmalasari.wallet.common.PageResponse;
import io.github.novitanurmalasari.wallet.idempotency.IdempotentExecutor;
import io.github.novitanurmalasari.wallet.ledger.LedgerEntryResponse;
import io.github.novitanurmalasari.wallet.transaction.MoneyMovementService;
import io.github.novitanurmalasari.wallet.transaction.TransactionDtos.AmountRequest;
import io.github.novitanurmalasari.wallet.transaction.TransactionDtos.TransactionResponse;
import io.github.novitanurmalasari.wallet.transaction.TransactionResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/accounts")
@Tag(name = "Accounts")
class AccountController {

    private final AccountService accounts;
    private final MoneyMovementService movements;
    private final IdempotentExecutor idempotency;

    AccountController(AccountService accounts, MoneyMovementService movements, IdempotentExecutor idempotency) {
        this.accounts = accounts;
        this.movements = movements;
        this.idempotency = idempotency;
    }

    @PostMapping
    @Operation(summary = "Open an account with a zero balance")
    ResponseEntity<AccountResponse> open(@Valid @RequestBody CreateAccountRequest request) {
        AccountResponse account = accounts.open(request);
        return ResponseEntity.created(URI.create("/api/v1/accounts/" + account.id())).body(account);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get an account and its current balance")
    AccountResponse get(@PathVariable UUID id) {
        return accounts.get(id);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Freeze or reactivate an account")
    AccountResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody ChangeStatusRequest request) {
        return accounts.changeStatus(id, request.status());
    }

    @GetMapping("/{id}/statement")
    @Operation(summary = "Ledger entries of the account, newest first")
    PageResponse<LedgerEntryResponse> statement(@PathVariable UUID id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return accounts.statement(id, page, size);
    }

    @PostMapping("/{id}/top-ups")
    @Operation(summary = "Add money to the account")
    ResponseEntity<TransactionResponse> topUp(@PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody AmountRequest request) {
        return TransactionResponses.created(idempotency.execute(idempotencyKey, "POST /accounts/" + id + "/top-ups",
                request, TransactionResponse.class,
                () -> TransactionResponse.from(movements.topUp(id, request.amount(), request.description()))));
    }

    @PostMapping("/{id}/withdrawals")
    @Operation(summary = "Take money out of the account")
    ResponseEntity<TransactionResponse> withdraw(@PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody AmountRequest request) {
        return TransactionResponses.created(idempotency.execute(idempotencyKey,
                "POST /accounts/" + id + "/withdrawals", request, TransactionResponse.class,
                () -> TransactionResponse.from(movements.withdraw(id, request.amount(), request.description()))));
    }
}
