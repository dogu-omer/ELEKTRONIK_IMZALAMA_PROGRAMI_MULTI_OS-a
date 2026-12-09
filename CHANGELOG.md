# Değişiklik günlüğü / Changelog

## esign v0.9.0 — Denetim günlüğü

- REST API her hazırlama, birleştirme, iptal ve doğrulama için **karma zincirli (SHA-256) denetim kaydı** yazar.
  Kişisel veri yok (KVKK/GDPR): yalnızca belge ve imzacı sertifikasının SHA-256 parmak izi, işlem, sonuç,
  biçim/seviye, süre, hata türü.
- Bellekte (varsayılan) veya PostgreSQL'de (`ESIGN_AUDIT_DB_URL`, `_USER`, `_PASSWORD`); tablo kendiliğinden
  oluşturulur, çok kopyalı yazımda advisory lock. `ESIGN_AUDIT_RETENTION` (365 gün) sonrası günlük temizlik.
- Yeni uçlar: `GET /api/v1/audit` ve `GET /api/v1/audit/verify` (yalnızca API anahtarı tanımlıysa).
- `docker compose --profile audit` ile isteğe bağlı PostgreSQL 17 hizmeti.
- Testlerdeki sabit tarihler, gerçek zamandan üretilen test sertifikalarıyla çakışıp CI'ı bozuyordu; düzeltildi.
- 120 test.

## esign v0.8.0 — Windows ve imzalı sürümler

- Windows MSI (`packaging/windows/build-msi.ps1`, jpackage + WiX 3): gömülü JRE, `esign-gui` Başlat menüsü ve
  masaüstü kısayolu, kurulum klasörü PATH'e (özel `packaging/windows/main.wxs`). CI'da windows-latest üzerinde
  derleme, test, sessiz kurulum/kaldırma denemesi.
- `Pkcs11LibraryLocator`: Windows aday yolları (`%SystemRoot%\System32\akisp11.dll`, `Program Files\AKIS` …).
  Masaüstü arayüzü son kütüphane yolunu `Preferences` ile hatırlar.
- Windows konsolunda stdout kodlaması zorlanmaz (Türkçe karakterler konsol kod sayfasıyla doğru görünür).
- Sürüm iş akışı: tüm dosyalar + SHA256SUMS Sigstore cosign (anahtarsız) ile imzalanır, GitHub artifact
  attestation üretilir. İsteğe bağlı Authenticode (PFX/signtool veya Azure Artifact Signing) — sır yoksa atlanır.
- 108 test.

## esign v0.7.0 — Masaüstü arayüzü

- Yeni `esign-desktop` modülü: Türkçe Swing arayüzü (İmzala / Doğrula / Hakkında). Dosya, kart sertifikası,
  biçim, profil, ayrık/görünür imza, PIN (parola kutusu, kullanım sonrası sıfırlanır), doğrulama sonucu.
- `esign gui`; konsolsuz başlatmada (Finder, uygulama menüsü) arayüz açılır. `.deb` menü kısayolu `esign-gui`.
- `VerificationText` `esign-validation` modülüne taşındı (CLI ve arayüz ortak kullanır).
- 105 test (masaüstü: 7). SoftHSM kartıyla Xvfb altında arayüzden imzalama denendi.

## esign v0.6.0 — Docker

- `Dockerfile` (çok aşamalı; kök olmayan kullanıcı, sağlık denetimi) ve `docker-compose.yml` (salt okunur kök,
  `cap_drop: ALL`, yalnızca 127.0.0.1). PostgreSQL gerekmediği için eklenmedi.
- CI'da görüntü derleme ve duman testi; sürümlerde `ghcr.io/dogu-omer/esign-api` yayımı.

## esign v0.5.0 — REST API

- Yeni `esign-api` modülü (Spring Boot 4.1, OpenAPI 3.1 / Swagger UI): `POST /api/v1/validations` doğrulama,
  `POST /api/v1/signatures/prepare` + `/{id}/complete` iki aşamalı imza (özel anahtar ve PIN sunucuya gitmez).
  Sunucu kart imzasını açık anahtarla doğrulamadan belge üretmez; oturumlar tek kullanımlık, süreli ve sınırlı.
  İsteğe bağlı `ESIGN_API_KEY` (X-API-Key). Veritabanı yok.
- `esign sign --server <url>`: kart bu bilgisayarda, imza sunucu üzerinden.
- 98 test (API: 15, istemci: 5). SoftHSM kartı → CLI → API kapsayıcısı uçtan uca denendi.

## esign v0.4.0 — Görünür PDF imzası

- `--visible`, `--visible-at`: PAdES görünür imza kutusu (ad, zaman, neden; Türkçe karakter destekli). 78 test.

## esign v0.3.1 — Güvenlik güncellemesi

- Bouncy Castle 1.80 → 1.86 (Dependabot: bcpkix, düzeltme 1.84). İşlev değişikliği yok.

## esign v0.3.0 — Faz 5

**TR**
- Yeni `esign verify` komutu: EU DSS ile ETSI EN 319 102-1 doğrulaması (belge özeti, imza, zincir, güvenilir kök,
  OCSP/CRL, zaman damgaları). Sonuç GEÇERLİ / BELİRSİZ / GEÇERSİZ; çıkış kodları 0 / 3 / 4.
  `--original` (ayrık imza), `--trust` veya `ESIGN_TRUST_DIR` (kök sertifikalar), `--offline`, `--report` (XML rapor).
- Uzun dönem imza profilleri: `esign sign --level bes|t|lt|lta`. LT, zincir ve OCSP/CRL yanıtlarını imzaya
  gömer; LTA ayrıca arşiv zaman damgası ekler. LT/LTA için `--tsa` ve `--trust` gerekir.
- Yeni modül `esign-validation`; `esign-dss-support` içinde `SignatureProfile`, `SignatureSettings`, `TrustSettings`.
- 71 otomatik test (test PKI: kök CA, CRL, iptal edilmiş sertifika, LT/LTA, PAdES/XAdES).

**EN**
- New `esign verify` command (ETSI EN 319 102-1 via EU DSS) with exit codes 0 valid / 3 indeterminate / 4 invalid.
- Long-term levels: `esign sign --level lt|lta` embeds chain and OCSP/CRL data (LTA adds an archive timestamp).

**Bilinen sınırlar / Known limits:** İmzager karşılıklı testleri ve gerçek Kamu SM/ESHS ortamında uçtan uca test
yapılmadı. Kök sertifikalar pakete eklenmez; kullanıcı resmî kaynaktan indirir. ESHS kimlik doğrulamalı zaman
damgası desteklenmez. macOS paketi notarize edilmemiştir. Yazılım herhangi bir kurum tarafından sertifikalandırılmamıştır.

Kurulum: README → "Kurulum / Installation". Bütünlük: `sha256sum -c SHA256SUMS.txt --ignore-missing`.

## esign v0.2.0 — Faz 4

**TR**
- CAdES, PAdES ve XAdES imzalarında isteğe bağlı RFC 3161 zaman damgası: `--tsa <url>` veya `ESIGN_TSA_URL` verilirse **T**, verilmezse **BES** profili.
- Gömülü Java çalışma ortamlı paketler: Linux `.deb` (amd64) ve macOS `.pkg` (Apple Silicon). Java kurmanız gerekmez.
- `esign version` komutu; Türkçe/İngilizce kapsamlı README, akademik makale taslağı (`docs/`).
- Lisans GPL-3.0 olarak güncellendi.
- 51 otomatik test (SoftHSM2 ile gerçek PKCS#11 testleri dahil).

**EN**
- Optional RFC 3161 timestamps for CAdES/PAdES/XAdES (`--tsa` → T profile, otherwise BES).
- Self-contained `.deb` and macOS `.pkg` with an embedded runtime; `esign.jar` for any OS with Java 21+.

**Bilinen sınırlar / Known limits:** imza doğrulama, OCSP/CRL, LT/LTA ve İmzager karşılıklı testleri sonraki fazlardadır.
ESHS kimlik doğrulamalı zaman damgası desteklenmez. macOS paketi notarize edilmemiştir.
Yazılım herhangi bir kurum tarafından sertifikalandırılmamıştır.

Kurulum: README → "Kurulum / Installation". Bütünlük: `sha256sum -c SHA256SUMS.txt --ignore-missing`.
