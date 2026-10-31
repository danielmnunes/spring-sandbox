package br.com.sandbox.financeiro;

import io.kurrent.dbclient.Position;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
class AccountProjectionStore {
    record Projection(UUID id, String owner, String currency, BigDecimal balance, long revision) {}
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    AccountProjectionStore(JdbcTemplate jdbc, TransactionTemplate transactions) {
        this.jdbc = jdbc;
        this.transactions = transactions;
    }

    Optional<Position> checkpoint() {
        return jdbc.queryForObject("select commit_position, prepare_position from projection_checkpoint where name = 'accounts'",
                (rs, row) -> rs.getLong(1) < 0 ? Optional.empty() : Optional.of(new Position(rs.getLong(1), rs.getLong(2))));
    }

    void apply(UUID id, long revision, Position position, AccountEvents.Event event) {
        transactions.executeWithoutResult(status -> {
            Position last = jdbc.queryForObject("select commit_position, prepare_position from projection_checkpoint where name = 'accounts' for update",
                    (rs, row) -> new Position(rs.getLong(1), rs.getLong(2)));
            if (last.getCommitUnsigned() != -1 && position.compareTo(last) <= 0) return;
            switch (event) {
                case AccountEvents.Opened opened -> {
                    if (revision != 0) throw new IllegalStateException("Revisão inválida na abertura");
                    jdbc.update("insert into account_projection (account_id, owner, balance, revision) values (?, ?, ?, ?)",
                            id, opened.owner(), BigDecimal.ZERO.setScale(2), revision);
                }
                case AccountEvents.Recorded entry -> {
                    BigDecimal delta = entry.type() == Entry.Type.CREDIT ? entry.amount() : entry.amount().negate();
                    int changed = jdbc.update("update account_projection set balance = balance + ?, revision = ? where account_id = ? and revision = ?",
                            delta, revision, id, revision - 1);
                    if (changed != 1) throw new IllegalStateException("Evento fora de ordem para conta " + id);
                }
            }
            jdbc.update("update projection_checkpoint set commit_position = ?, prepare_position = ? where name = 'accounts'",
                    position.getCommitUnsigned(), position.getPrepareUnsigned());
        });
    }

    Optional<Projection> find(UUID id) {
        List<Projection> results = jdbc.query("select owner, balance, revision from account_projection where account_id = ?",
                (rs, row) -> new Projection(id, rs.getString(1), "BRL", rs.getBigDecimal(2), rs.getLong(3)), id);
        return results.stream().findFirst();
    }
}
