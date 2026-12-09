package io.github.doguomer.esign.api.audit;

import java.util.Objects;

/**
 * Denetim kaydına yazılan olay. KVKK/GDPR gereği kişisel veri içermez: belge içeriği, dosya adı, imzacı adı,
 * T.C. kimlik no veya IP adresi tutulmaz. Belge ve sertifika yalnızca SHA-256 özetleriyle (takma ad) temsil edilir.
 * Audit event without personal data: documents and certificates appear only as SHA-256 fingerprints.
 *
 * @param operation       işlem
 * @param outcome         sonuç
 * @param format          CAdES/PAdES/XAdES veya boş
 * @param level           ör. PAdES-BES; doğrulamada genel sonuç (VALID/INDETERMINATE/INVALID)
 * @param documentSha256  işlenen belgenin özeti (hex) veya boş
 * @param signerSha256    imzacı sertifikasının parmak izi (hex) veya boş
 * @param detail          hata sınıfı adı gibi kısa, kişisel veri içermeyen açıklama veya boş
 * @param durationMs      işlem süresi
 */
public record AuditEvent(Operation operation, Outcome outcome, String format, String level, String documentSha256,
        String signerSha256, String detail, long durationMs) {

    public enum Operation { PREPARE, COMPLETE, CANCEL, VALIDATE }

    public enum Outcome { SUCCESS, FAILURE }

    public AuditEvent {
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(outcome, "outcome");
        format = clean(format, 32);
        level = clean(level, 32);
        documentSha256 = hex(documentSha256);
        signerSha256 = hex(signerSha256);
        detail = clean(detail, 120);
        durationMs = Math.max(0, durationMs);
    }

    private static String clean(String s, int max) {
        if (s == null || s.isBlank()) {
            return "";
        }
        String t = s.strip().replaceAll("[^A-Za-z0-9_.:-]", "_");
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String hex(String s) {
        if (s == null || s.isBlank()) {
            return "";
        }
        if (!s.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("SHA-256 özeti 64 küçük hex karakter olmalı");
        }
        return s;
    }
}
