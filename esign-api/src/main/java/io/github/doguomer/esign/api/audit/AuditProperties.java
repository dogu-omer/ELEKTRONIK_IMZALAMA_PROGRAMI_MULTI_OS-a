package io.github.doguomer.esign.api.audit;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Denetim günlüğü ayarları (ortam değişkenleri; parola depoya yazılmaz):
 * ESIGN_AUDIT_DB_URL (ör. jdbc:postgresql://db:5432/esign), ESIGN_AUDIT_DB_USER, ESIGN_AUDIT_DB_PASSWORD,
 * ESIGN_AUDIT_RETENTION (varsayılan 365d), ESIGN_AUDIT_MEMORY_CAPACITY (veritabanı yoksa, varsayılan 10000).
 */
@ConfigurationProperties(prefix = "esign.audit")
public record AuditProperties(String dbUrl, String dbUser, String dbPassword, Duration retention,
        Integer memoryCapacity) {

    public AuditProperties {
        retention = retention == null ? Duration.ofDays(365) : retention;
        memoryCapacity = memoryCapacity == null ? 10_000 : memoryCapacity;
        if (retention.isNegative() || retention.isZero()) {
            throw new IllegalArgumentException("ESIGN_AUDIT_RETENTION pozitif olmalı");
        }
    }

    public boolean hasDatabase() {
        return dbUrl != null && !dbUrl.isBlank();
    }

    @Override
    public String toString() {
        return "AuditProperties[dbUrl=" + (hasDatabase() ? "<tanımlı>" : "-") + ", retention=" + retention + "]";
    }
}
