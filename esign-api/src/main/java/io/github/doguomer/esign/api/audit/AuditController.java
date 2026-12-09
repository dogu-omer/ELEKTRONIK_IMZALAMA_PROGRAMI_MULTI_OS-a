package io.github.doguomer.esign.api.audit;

import io.github.doguomer.esign.api.EsignProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Denetim kayıtları yalnızca ESIGN_API_KEY tanımlıyken açılır. Audit endpoints require an API key. */
@RestController
@RequestMapping("/api/v1/audit")
@Tag(name = "Denetim / Audit", description = "Zincirlenmiş (SHA-256) ve kişisel veri içermeyen işlem kayıtları")
class AuditController {

    private final AuditLog log;
    private final EsignProperties props;

    AuditController(AuditLog log, EsignProperties props) {
        this.log = log;
        this.props = props;
    }

    record Entry(long seq, Instant time, String operation, String outcome, String format, String level,
            String documentSha256, String signerSha256, String detail, long durationMs, String prevHash,
            String hash) {
        static Entry of(AuditRecord r) {
            var e = r.event();
            return new Entry(r.seq(), r.time(), e.operation().name(), e.outcome().name(), e.format(), e.level(),
                    e.documentSha256(), e.signerSha256(), e.detail(), e.durationMs(), r.prevHash(), r.hash());
        }
    }

    record ChainStatus(boolean intact, Long brokenAtSeq, long records, String backend) {}

    @Operation(summary = "Son kayıtlar / Recent entries")
    @GetMapping
    List<Entry> recent(@RequestParam(name = "limit", defaultValue = "50") int limit) {
        guard();
        return log.recent(Math.clamp(limit, 1, 500)).stream().map(Entry::of).toList();
    }

    @Operation(summary = "Zinciri doğrula / Verify hash chain",
            description = "Kayıtlardan biri değiştirilmiş, silinmiş veya araya eklenmişse intact=false ve ilk bozuk sıra.")
    @GetMapping("/verify")
    ChainStatus verify() {
        guard();
        var broken = log.verify();
        return new ChainStatus(broken.isEmpty(), broken.orElse(null), log.count(), log.backend());
    }

    private void guard() {
        if (!props.hasApiKey()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Denetim kayıtları için sunucuda ESIGN_API_KEY tanımlanmalı");
        }
    }
}
