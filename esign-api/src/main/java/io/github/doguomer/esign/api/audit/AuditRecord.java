package io.github.doguomer.esign.api.audit;

import java.time.Instant;

/**
 * Zincirlenmiş denetim kaydı: {@code hash = SHA-256(prevHash | seq | time | olay alanları)}. Bir kayıt
 * değiştirilir, silinir veya araya eklenirse {@link AuditChain#verify} kırılan sırayı bildirir.
 * Hash-chained audit record (tamper-evident).
 */
public record AuditRecord(long seq, Instant time, AuditEvent event, String prevHash, String hash) {}
