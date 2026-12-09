package io.github.doguomer.esign.api.audit;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * Veritabanı tanımlı değilken kullanılan sınırlı bellek içi günlük; yeniden başlatmada kaybolur.
 * Bounded in-memory log used when no database is configured.
 */
public final class InMemoryAuditLog implements AuditLog {

    private final Clock clock;
    private final int capacity;
    private final Deque<AuditRecord> records = new ArrayDeque<>();
    private long nextSeq = 1;
    private String lastHash = AuditChain.GENESIS;

    public InMemoryAuditLog(Clock clock, int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity >= 1 olmalı");
        }
        this.clock = clock;
        this.capacity = capacity;
    }

    @Override
    public synchronized AuditRecord append(AuditEvent event) {
        AuditRecord r = AuditChain.link(nextSeq++, clock.instant(), event, lastHash);
        lastHash = r.hash();
        records.addLast(r);
        while (records.size() > capacity) {
            records.removeFirst();
        }
        return r;
    }

    @Override
    public synchronized List<AuditRecord> recent(int limit) {
        List<AuditRecord> out = new ArrayList<>();
        var it = records.descendingIterator();
        while (it.hasNext() && out.size() < limit) {
            out.add(it.next());
        }
        return out;
    }

    @Override
    public synchronized Optional<Long> verify() {
        return AuditChain.verify(List.copyOf(records));
    }

    @Override
    public synchronized int purgeBefore(Instant cutoff) {
        int n = 0;
        while (!records.isEmpty() && records.peekFirst().time().isBefore(cutoff)) {
            records.removeFirst();
            n++;
        }
        return n;
    }

    @Override
    public synchronized long count() {
        return records.size();
    }

    @Override
    public String backend() {
        return "memory";
    }
}
