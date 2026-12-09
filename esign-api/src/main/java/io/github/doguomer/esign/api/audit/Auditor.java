package io.github.doguomer.esign.api.audit;

import io.github.doguomer.esign.api.audit.AuditEvent.Operation;
import io.github.doguomer.esign.api.audit.AuditEvent.Outcome;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Denetim yazımı asıl işlemi asla bozmaz: günlük yazılamazsa uyarı loglanır, istek yine yanıtlanır.
 * Audit failures never break the business operation.
 */
@Component
public class Auditor {

    private static final Logger LOG = LoggerFactory.getLogger(Auditor.class);

    private final AuditLog log;
    private final Clock clock;

    public Auditor(AuditLog log, Clock clock) {
        this.log = log;
        this.clock = clock;
    }

    /** Başlangıç zamanı (ms). */
    public long start() {
        return clock.millis();
    }

    public void success(Operation op, long startedAt, String format, String level, String docSha, String signerSha) {
        write(new AuditEvent(op, Outcome.SUCCESS, format, level, docSha, signerSha, "", clock.millis() - startedAt));
    }

    public void failure(Operation op, long startedAt, String docSha, Throwable error) {
        write(new AuditEvent(op, Outcome.FAILURE, "", "", docSha, "", error.getClass().getSimpleName(),
                clock.millis() - startedAt));
    }

    private void write(AuditEvent e) {
        try {
            log.append(e);
        } catch (RuntimeException ex) {
            LOG.warn("Denetim kaydı yazılamadı: {}", ex.getClass().getSimpleName());
        }
    }
}
