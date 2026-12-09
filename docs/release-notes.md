## esign v0.9.0 — Denetim günlüğü / Audit log

**TR**
- REST API artık her imza hazırlama, birleştirme, iptal ve doğrulama işlemini **zincirlenmiş** (SHA-256 karma
  zinciri) bir denetim günlüğüne yazar; kayıt değiştirilirse `GET /api/v1/audit/verify` bunu gösterir.
- **Kişisel veri tutulmaz** (KVKK 6698 m.4, GDPR m.5): ad, kimlik no, dosya adı, IP yok; yalnızca belgenin ve
  imzacı sertifikasının SHA-256 parmak izi, işlem, sonuç, imza seviyesi ve süre.
- Varsayılan bellekte; kalıcı kayıt için PostgreSQL: `ESIGN_AUDIT_DB_URL`, `ESIGN_AUDIT_DB_USER`,
  `ESIGN_AUDIT_DB_PASSWORD`. Docker: `docker compose --profile audit up -d`.
- Denetim uçları yalnızca `ESIGN_API_KEY` tanımlıysa açılır. Saklama süresi `ESIGN_AUDIT_RETENTION`
  (varsayılan 365 gün).

**EN**
- Hash-chained, PII-free audit log for every API operation; in-memory or PostgreSQL.
- New endpoints `/api/v1/audit` and `/api/v1/audit/verify` (require an API key to be configured).
- Optional PostgreSQL 17 service via `docker compose --profile audit`.

**Bilinen sınırlar / Known limits:** Zincirin sonundan kayıt silinmesi (kesme) karma zinciriyle ayırt edilemez;
yedek veya WORM depolama önerilir. MSI hâlâ Authenticode ile imzasızdır. İmzager karşılıklı testleri ve
kimlik doğrulamalı ESHS zaman damgası kullanıcı verisi beklemektedir.
