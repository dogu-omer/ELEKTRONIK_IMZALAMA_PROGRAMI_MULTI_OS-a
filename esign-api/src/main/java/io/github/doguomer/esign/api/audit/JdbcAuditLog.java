package io.github.doguomer.esign.api.audit;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * PostgreSQL (veya uyumlu) tablosunda kalıcı denetim günlüğü. Tablo yoksa oluşturulur. Birden çok API örneği
 * aynı veritabanını kullanabilir: ekleme PostgreSQL danışma kilidiyle (advisory lock) sıraya alınır.
 * Persistent audit log; appends are serialized with a PostgreSQL advisory lock across instances.
 */
public final class JdbcAuditLog implements AuditLog {

    static final String TABLE = "esign_audit";
    private static final long LOCK_KEY = 0x65_73_69_67_6EL; // "esign"

    private final DataSource ds;
    private final Clock clock;
    private final boolean postgres;

    public JdbcAuditLog(DataSource ds, Clock clock) {
        this.ds = ds;
        this.clock = clock;
        try (Connection c = ds.getConnection()) {
            postgres = c.getMetaData().getDatabaseProductName().toLowerCase().contains("postgres");
            try (var st = c.createStatement()) {
                st.execute("CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                        + "seq BIGINT PRIMARY KEY, "
                        + "event_time TIMESTAMP WITH TIME ZONE NOT NULL, "
                        + "operation VARCHAR(16) NOT NULL, "
                        + "outcome VARCHAR(16) NOT NULL, "
                        + "format VARCHAR(32) NOT NULL, "
                        + "level VARCHAR(32) NOT NULL, "
                        + "document_sha256 CHAR(64) NOT NULL, "
                        + "signer_sha256 CHAR(64) NOT NULL, "
                        + "detail VARCHAR(120) NOT NULL, "
                        + "duration_ms BIGINT NOT NULL, "
                        + "prev_hash CHAR(64) NOT NULL, "
                        + "hash CHAR(64) NOT NULL)");
                st.execute("CREATE INDEX IF NOT EXISTS " + TABLE + "_time ON " + TABLE + " (event_time)");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Denetim veritabanına bağlanılamadı: " + e.getMessage(), e);
        }
    }

    @Override
    public AuditRecord append(AuditEvent event) {
        synchronized (this) {
            try (Connection c = ds.getConnection()) {
                c.setAutoCommit(false);
                try {
                    if (postgres) {
                        try (var ps = c.prepareStatement("SELECT pg_advisory_xact_lock(?)")) {
                            ps.setLong(1, LOCK_KEY);
                            ps.execute();
                        }
                    }
                    long seq = 1;
                    String prev = AuditChain.GENESIS;
                    try (var st = c.createStatement();
                            ResultSet rs = st.executeQuery(
                                    "SELECT seq, hash FROM " + TABLE + " ORDER BY seq DESC LIMIT 1")) {
                        if (rs.next()) {
                            seq = rs.getLong(1) + 1;
                            prev = rs.getString(2).strip();
                        }
                    }
                    AuditRecord r = AuditChain.link(seq, clock.instant(), event, prev);
                    insert(c, r);
                    c.commit();
                    return r;
                } catch (SQLException | RuntimeException e) {
                    c.rollback();
                    throw e;
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Denetim kaydı yazılamadı: " + e.getMessage(), e);
            }
        }
    }

    private static void insert(Connection c, AuditRecord r) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + TABLE
                + " (seq, event_time, operation, outcome, format, level, document_sha256, signer_sha256, detail,"
                + " duration_ms, prev_hash, hash) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)")) {
            AuditEvent e = r.event();
            ps.setLong(1, r.seq());
            ps.setTimestamp(2, Timestamp.from(r.time()));
            ps.setString(3, e.operation().name());
            ps.setString(4, e.outcome().name());
            ps.setString(5, e.format());
            ps.setString(6, e.level());
            ps.setString(7, pad(e.documentSha256()));
            ps.setString(8, pad(e.signerSha256()));
            ps.setString(9, e.detail());
            ps.setLong(10, e.durationMs());
            ps.setString(11, r.prevHash());
            ps.setString(12, r.hash());
            ps.executeUpdate();
        }
    }

    /** CHAR(64) boş değeri boşlukla doldurur; okurken strip edilir. */
    private static String pad(String hex) {
        return hex.isEmpty() ? " ".repeat(64) : hex;
    }

    @Override
    public List<AuditRecord> recent(int limit) {
        return query("SELECT * FROM " + TABLE + " ORDER BY seq DESC LIMIT " + Math.max(0, limit));
    }

    @Override
    public Optional<Long> verify() {
        return AuditChain.verify(query("SELECT * FROM " + TABLE + " ORDER BY seq ASC"));
    }

    @Override
    public int purgeBefore(Instant cutoff) {
        try (Connection c = ds.getConnection();
                var ps = c.prepareStatement("DELETE FROM " + TABLE + " WHERE event_time < ?")) {
            ps.setTimestamp(1, Timestamp.from(cutoff));
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Eski denetim kayıtları silinemedi: " + e.getMessage(), e);
        }
    }

    @Override
    public long count() {
        try (Connection c = ds.getConnection(); var st = c.createStatement();
                ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + TABLE)) {
            rs.next();
            return rs.getLong(1);
        } catch (SQLException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    @Override
    public String backend() {
        return "jdbc";
    }

    private List<AuditRecord> query(String sql) {
        try (Connection c = ds.getConnection(); var st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            List<AuditRecord> out = new ArrayList<>();
            while (rs.next()) {
                var e = new AuditEvent(AuditEvent.Operation.valueOf(rs.getString("operation")),
                        AuditEvent.Outcome.valueOf(rs.getString("outcome")), rs.getString("format"),
                        rs.getString("level"), rs.getString("document_sha256").strip(),
                        rs.getString("signer_sha256").strip(), rs.getString("detail"), rs.getLong("duration_ms"));
                out.add(new AuditRecord(rs.getLong("seq"), rs.getTimestamp("event_time").toInstant(), e,
                        rs.getString("prev_hash").strip(), rs.getString("hash").strip()));
            }
            return out;
        } catch (SQLException e) {
            throw new IllegalStateException("Denetim kayıtları okunamadı: " + e.getMessage(), e);
        }
    }
}
