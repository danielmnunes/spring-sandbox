package br.com.sandbox.financeiro;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface EntryRepository extends JpaRepository<Entry, UUID> {
    List<Entry> findByAccountIdOrderByCreatedAtAscIdAsc(UUID accountId);

    @Query("select coalesce(sum(case when e.type = br.com.sandbox.financeiro.Entry.Type.CREDIT then e.amount else -e.amount end), 0) from Entry e where e.account.id = :accountId")
    BigDecimal balance(@Param("accountId") UUID accountId);
}
