package io.github.doguomer.esign.api.audit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/** Denetim zincirinin özet hesabı ve doğrulaması. Hash chain computation and verification. */
public final class AuditChain {

    /** İlk kaydın önceki özeti. */
    public static final String GENESIS = "0".repeat(64);

    private AuditChain() {}

    /** Saat milisaniyeye yuvarlanır ki veritabanı gidiş-dönüşünde özet değişmesin. */
    public static Instant normalize(Instant t) {
        return t.truncatedTo(ChronoUnit.MILLIS);
    }

    public static AuditRecord link(long seq, Instant time, AuditEvent e, String prevHash) {
        Instant t = normalize(time);
        return new AuditRecord(seq, t, e, prevHash, hash(seq, t, e, prevHash));
    }

    static String hash(long seq, Instant time, AuditEvent e, String prevHash) {
        // Alanlar '|' ile ayrılır; alan değerleri AuditEvent'te '|' içermeyecek biçimde temizlenir.
        String canonical = String.join("|", "v1", prevHash, Long.toString(seq), Long.toString(time.toEpochMilli()),
                e.operation().name(), e.outcome().name(), e.format(), e.level(), e.documentSha256(),
                e.signerSha256(), e.detail(), Long.toString(e.durationMs()));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Sıralı kayıtları doğrular. İlk kaydın {@code prevHash} değeri olduğu gibi kabul edilir (saklama süresi
     * dolan eski kayıtlar silinmiş olabilir).
     *
     * @return ilk bozuk kaydın sıra numarası; zincir sağlamsa boş
     */
    public static Optional<Long> verify(List<AuditRecord> ordered) {
        AuditRecord prev = null;
        for (AuditRecord r : ordered) {
            if (prev != null && (r.seq() != prev.seq() + 1 || !r.prevHash().equals(prev.hash()))) {
                return Optional.of(r.seq());
            }
            if (!hash(r.seq(), r.time(), r.event(), r.prevHash()).equals(r.hash())) {
                return Optional.of(r.seq());
            }
            prev = r;
        }
        return Optional.empty();
    }
}
