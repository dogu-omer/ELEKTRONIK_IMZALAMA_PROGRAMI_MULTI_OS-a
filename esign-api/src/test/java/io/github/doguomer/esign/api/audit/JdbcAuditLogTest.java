package io.github.doguomer.esign.api.audit;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import io.github.doguomer.esign.api.audit.AuditEvent.Operation;
import io.github.doguomer.esign.api.audit.AuditEvent.Outcome;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** JDBC arka ucu; H2 PostgreSQL kipinde. */
class JdbcAuditLogTest {

    HikariDataSource ds;
    final Clock clock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void open() {
        ds = new HikariDataSource();
        ds.setJdbcUrl("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
    }

    @AfterEach
    void close() {
        ds.close();
    }

    @Test
    void appendReadVerifyAndSurviveRestart() {
        var log = new JdbcAuditLog(ds, clock);
        log.append(new AuditEvent(Operation.PREPARE, Outcome.SUCCESS, "PAdES", "PAdES-BASELINE-B",
                "b".repeat(64), "c".repeat(64), "", 12));
        log.append(new AuditEvent(Operation.COMPLETE, Outcome.FAILURE, "", "", "", "", "TokenException", 3));
        assertEquals(2, log.count());
        var recent = log.recent(10);
        assertEquals(2, recent.get(0).seq());
        assertEquals("", recent.get(0).event().documentSha256());
        assertEquals("c".repeat(64), recent.get(1).event().signerSha256());
        assertEquals(Optional.empty(), log.verify());
        assertEquals("jdbc", log.backend());

        var reopened = new JdbcAuditLog(ds, clock);
        var third = reopened.append(new AuditEvent(Operation.CANCEL, Outcome.SUCCESS, "", "", "", "", "", 0));
        assertEquals(3, third.seq());
        assertEquals(recent.get(0).hash(), third.prevHash());
        assertEquals(Optional.empty(), reopened.verify());
    }

    @Test
    void tamperingInTheDatabaseIsDetected() throws SQLException {
        var log = new JdbcAuditLog(ds, clock);
        for (int i = 0; i < 4; i++) {
            log.append(new AuditEvent(Operation.VALIDATE, Outcome.SUCCESS, "CAdES", "VALID", "d".repeat(64), "", "", i));
        }
        try (var c = ds.getConnection(); var st = c.createStatement()) {
            st.executeUpdate("UPDATE " + JdbcAuditLog.TABLE + " SET level = 'INVALID' WHERE seq = 2");
        }
        assertEquals(Optional.of(2L), log.verify());
    }

    @Test
    void purgeRemovesOldRecords() {
        var log = new JdbcAuditLog(ds, clock);
        log.append(new AuditEvent(Operation.CANCEL, Outcome.SUCCESS, "", "", "", "", "", 0));
        assertEquals(0, log.purgeBefore(clock.instant()));
        assertEquals(1, log.purgeBefore(clock.instant().plusSeconds(1)));
        assertEquals(0, log.count());
    }
}
