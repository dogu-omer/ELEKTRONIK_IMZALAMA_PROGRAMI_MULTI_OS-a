package io.github.doguomer.esign.api.audit;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import io.github.doguomer.esign.api.audit.AuditEvent.Operation;
import io.github.doguomer.esign.api.audit.AuditEvent.Outcome;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Gerçek PostgreSQL (isteğe bağlı): ESIGN_TEST_PG_URL, ESIGN_TEST_PG_USER, ESIGN_TEST_PG_PASSWORD verilirse çalışır.
 * İki API kopyası aynı tabloya eşzamanlı yazar; advisory lock zinciri sağlam tutmalı.
 */
@EnabledIfEnvironmentVariable(named = "ESIGN_TEST_PG_URL", matches = "jdbc:postgresql:.+")
class JdbcAuditLogPostgresTest {

    static HikariDataSource ds() {
        var ds = new HikariDataSource();
        ds.setJdbcUrl(System.getenv("ESIGN_TEST_PG_URL"));
        ds.setUsername(System.getenv("ESIGN_TEST_PG_USER"));
        ds.setPassword(System.getenv("ESIGN_TEST_PG_PASSWORD"));
        ds.setMaximumPoolSize(4);
        return ds;
    }

    @Test
    void concurrentInstancesKeepTheChainIntact() throws Exception {
        try (var a = ds(); var b = ds()) {
            try (var c = a.getConnection(); var st = c.createStatement()) {
                st.execute("DROP TABLE IF EXISTS " + JdbcAuditLog.TABLE);
            }
            var logA = new JdbcAuditLog(a, Clock.systemUTC());
            var logB = new JdbcAuditLog(b, Clock.systemUTC());
            var pool = Executors.newFixedThreadPool(8);
            for (int i = 0; i < 200; i++) {
                var log = i % 2 == 0 ? logA : logB;
                pool.submit(() -> log.append(
                        new AuditEvent(Operation.VALIDATE, Outcome.SUCCESS, "CAdES", "VALID", "e".repeat(64), "", "", 1)));
            }
            pool.shutdown();
            assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));
            assertEquals(200, logA.count());
            assertEquals(Optional.empty(), logB.verify());
            assertEquals(200, logA.recent(1).get(0).seq());
        }
    }
}
