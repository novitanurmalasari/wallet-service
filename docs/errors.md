# Error codes

Errors are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details
(`Content-Type: application/problem+json`). Besides the standard fields, every error has a
stable `code` that clients can switch on.

```json
{
  "type": "https://github.com/novitanurmalasari/wallet-service/blob/main/docs/errors.md#insufficient-funds",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "Account 7183ce5e-... does not have enough balance",
  "instance": "/api/v1/accounts/7183ce5e-.../withdrawals",
  "code": "INSUFFICIENT_FUNDS"
}
```

| Code | HTTP | Meaning |
|---|---|---|
| <a id="validation-failed"></a>`VALIDATION_FAILED` | 400 | The body is invalid. `errors` maps each field to its message. |
| <a id="invalid-idempotency-key"></a>`INVALID_IDEMPOTENCY_KEY` | 400 | `Idempotency-Key` is empty, longer than 100 characters, or has spaces / non-ASCII characters. |
| <a id="account-not-found"></a>`ACCOUNT_NOT_FOUND` | 404 | No account with this id. |
| <a id="transaction-not-found"></a>`TRANSACTION_NOT_FOUND` | 404 | No transaction with this id. |
| <a id="insufficient-funds"></a>`INSUFFICIENT_FUNDS` | 422 | The balance is lower than the amount. Nothing was changed. |
| <a id="account-not-active"></a>`ACCOUNT_NOT_ACTIVE` | 422 | The account is frozen: money cannot move in or out. |
| <a id="currency-mismatch"></a>`CURRENCY_MISMATCH` | 422 | A transfer between accounts with different currencies. |
| <a id="same-account-transfer"></a>`SAME_ACCOUNT_TRANSFER` | 422 | Source and target account are the same. |
| <a id="idempotency-key-reused"></a>`IDEMPOTENCY_KEY_REUSED` | 422 | The key was already used for a different request (other body or other endpoint). Use a new key. |

A missing `Idempotency-Key` header returns a plain `400 Bad Request` problem.
