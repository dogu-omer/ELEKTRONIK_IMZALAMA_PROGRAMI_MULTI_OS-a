package io.github.doguomer.esign.api.audit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.doguomer.esign.api.audit.AuditEvent.Operation;
import io.github.doguomer.esign.api.audit.AuditEvent.Outcome;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Karma zinciri: değiştirme, silme, araya ekleme ve sıra bozma tespit edilir. */
class AuditChainTest {

    static final String DOC = "a".repeat(64);

    static AuditEvent event(Operation op) {
        return new AuditEvent(op, Outcome.SUCCESS, "CAdES", "CAdES-BES", DOC, "", "", 5);
    }

    static List<AuditRecord> chain(int n) {
        var out = new ArrayList<AuditRecord>();
        String prev = AuditChain.GENESIS;
        Instant t = Instant.parse("2026-12-01T10:00:00Z");
        for (int i = 1; i <= n; i++) {
            var r = AuditChain.link(i, t.plusSeconds(i), event(Operation.PREPARE), prev);
            out.add(r);
            prev = r.hash();
        }
        return out;
    }

    @Test
    void intactChainVerifies() {
        assertEquals(Optional.empty(), AuditChain.verify(chain(5)));
        assertEquals(Optional.empty(), AuditChain.verify(List.of()));
    }

    @Test
    void modifiedEventIsDetected() {
        var c = chain(5);
        var r = c.get(2);
        var forged = new AuditEvent(Operation.PREPARE, Outcome.FAILURE, "CAdES", "CAdES-BES", DOC, "", "", 5);
        c.set(2, new AuditRecord(r.seq(), r.time(), forged, r.prevHash(), r.hash()));
        assertEquals(Optional.of(3L), AuditChain.verify(c));
    }

    @Test
    void recomputedHashStillBreaksTheNextLink() {
        var c = chain(5);
        var r = c.get(2);
        c.set(2, AuditChain.link(r.seq(), r.time(), event(Operation.CANCEL), r.prevHash()));
        assertEquals(Optional.of(4L), AuditChain.verify(c));
    }

    @Test
    void deletedRecordIsDetected() {
        var c = chain(5);
        c.remove(2);
        assertEquals(Optional.of(4L), AuditChain.verify(c));
    }

    @Test
    void insertedRecordIsDetected() {
        var c = chain(5);
        c.add(2, AuditChain.link(3, Instant.parse("2026-12-01T10:00:03Z"), event(Operation.CANCEL),
                c.get(1).hash()));
        assertTrue(AuditChain.verify(c).isPresent());
    }

    @Test
    void timeIsTruncatedToMillis() {
        Instant t = Instant.parse("2026-12-01T10:00:00.123456789Z");
        assertEquals(Instant.parse("2026-12-01T10:00:00.123Z"), AuditChain.normalize(t));
    }

    @Test
    void eventRejectsNonHexFingerprintsAndSanitisesText() {
        assertThrows(IllegalArgumentException.class,
                () -> new AuditEvent(Operation.VALIDATE, Outcome.SUCCESS, "", "", "Ali Veli", "", "", 0));
        var e = new AuditEvent(Operation.VALIDATE, Outcome.FAILURE, "X\nY", "", "", "", "a b/c", -3);
        assertEquals("X_Y", e.format());
        assertEquals("a_b_c", e.detail());
        assertEquals(0, e.durationMs());
    }

    @Test
    void inMemoryLogAppendsVerifiesAndPurges() {
        var clock = Clock.fixed(Instant.parse("2026-12-01T10:00:00Z"), ZoneOffset.UTC);
        var log = new InMemoryAuditLog(clock, 3);
        for (int i = 0; i < 5; i++) {
            log.append(event(Operation.VALIDATE));
        }
        assertEquals(3, log.count());
        assertEquals(5, log.recent(10).get(0).seq());
        assertEquals(Optional.empty(), log.verify());
        assertEquals(3, log.purgeBefore(clock.instant().plus(Duration.ofSeconds(1))));
        assertEquals(0, log.count());
        assertEquals("memory", log.backend());
    }
}
