package io.github.novitanurmalasari.wallet.ledger;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Newest first; the transaction is fetched in the same query to avoid N+1 selects. */
    @EntityGraph(attributePaths = "transaction")
    Page<LedgerEntry> findByAccountIdOrderByIdDesc(UUID accountId, Pageable pageable);
}
