package io.github.doguomer.esign.api.audit;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Değiştirilemez (yalnızca ekleme) denetim günlüğü. Append-only audit log. */
public interface AuditLog {

    AuditRecord append(AuditEvent event);

    /** En yeni kayıtlar, yeniden eskiye. */
    List<AuditRecord> recent(int limit);

    /** Tüm zinciri doğrular; ilk bozuk sıra numarasını döndürür. */
    Optional<Long> verify();

    /** Saklama süresi dolan kayıtları siler; silinen kayıt sayısı. */
    int purgeBefore(Instant cutoff);

    long count();

    /** "memory" veya "jdbc". */
    String backend();
}
