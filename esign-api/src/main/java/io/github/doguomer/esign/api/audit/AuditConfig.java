package io.github.doguomer.esign.api.audit;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Veritabanı adresi verilirse kalıcı (PostgreSQL), verilmezse bellek içi denetim günlüğü. */
@Configuration
@EnableScheduling
class AuditConfig {

    private static final Logger LOG = LoggerFactory.getLogger(AuditConfig.class);

    private AuditLog log;
    private AuditProperties props;
    private Clock clock;

    @Bean(destroyMethod = "")
    AuditLog auditLog(AuditProperties p, Clock clock) {
        this.props = p;
        this.clock = clock;
        if (p.hasDatabase()) {
            var hc = new HikariConfig();
            hc.setJdbcUrl(p.dbUrl().strip());
            hc.setUsername(p.dbUser());
            hc.setPassword(p.dbPassword());
            hc.setMaximumPoolSize(4);
            hc.setPoolName("esign-audit");
            log = new JdbcAuditLog(new HikariDataSource(hc), clock);
        } else {
            log = new InMemoryAuditLog(clock, p.memoryCapacity());
        }
        LOG.info("Denetim günlüğü: {} (saklama {})", log.backend(), p.retention());
        return log;
    }

    /** Günde bir kez saklama süresi dolan kayıtları siler (KVKK m.7: amaç için gereken süreden uzun tutulmaz). */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT24H")
    void purge() {
        if (log != null) {
            int n = log.purgeBefore(clock.instant().minus(props.retention()));
            if (n > 0) {
                LOG.info("Saklama süresi dolan {} denetim kaydı silindi", n);
            }
        }
    }
}
