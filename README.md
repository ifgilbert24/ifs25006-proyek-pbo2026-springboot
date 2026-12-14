# Sistem Penggajian Karyawan (Payroll)

Aplikasi web penggajian karyawan berbasis Java 25, Spring Boot 4.1.2, Vaadin 25.3.4, dan JDBC PostgreSQL dengan Clean Architecture untuk konteks regulasi Indonesia (PPh 21 metode TER dan true-up masa pajak terakhir, BPJS Kesehatan, BPJS Ketenagakerjaan JHT/JP/JKK/JKM, lembur, dan THR).

## Fitur Utama

- **Manajemen Karyawan & Gaji**: data karyawan, departemen, riwayat gaji pokok bertanggal efektif (tanggal 1), tunjangan tetap maupun per-hari-hadir, dan pembuatan akun karyawan (`EMPLOYEE`) otomatis dengan password sementara.
- **Absensi & Penyesuaian**: pencatatan hadir, sakit, izin/cuti, alpha, jam lembur hari kerja dan hari istirahat, tombol isi hadir penuh massal, impor absensi CSV, serta penyesuaian (`EARNING`/`DEDUCTION`) dan usulan THR.
- **Siklus Payroll & Maker-Checker**: siklus status `DRAFT -> CALCULATED -> APPROVED -> PAID` beserta pemeriksaan kesiapan data (`ReadinessIssue`), snapshot slip tidak berubah setelah `PAID`, dan pemisahan tugas penghitung (`HR`) vs penyetuju (`FINANCE`).
- **Keamanan & Jejak Audit**: sesi cookie bertanda tangan HMAC-SHA256 (`payroll_auth`), hash kata sandi SHA-256 bersalt, penguncian akun 15 menit setelah 5 gagal login, enkripsi AES-256-GCM kolom sensitif (NIK, NPWP, nomor rekening), masking tampilan dengan audit log `revealSensitive`, dan audit log append-only.
- **Antarmuka Modern & Responsif**: tata letak sidebar berikon yang dapat diciutkan, Command Palette (`Ctrl+K`), tema terang dan gelap (`ThemeToggle`), hero dua kolom pada `/login` & `/register`, grafik SVG inline (`MiniBarChart`, `DonutChart`, `Sparkline`, `RingProgress`, `WaterfallChart`), avatar inisial, dan linimasa.
- **AI Payroll Copilot & Tata Kelola AI**: asisten percakapan berbasis data terverifikasi (pola planner-executor dengan streaming SSE), panel risiko run (`RiskScorer` deterministik), rekomendasi kesiapan, penjelasan selisih slip gaji, simulasi proyeksi biaya (`ScenarioSimulator`), impor pintar CSV/teks, draf komunikasi, laporan eksekutif, serta halaman `/ai-status` khusus Admin dengan ping kesehatan, rate limit, cache, umpan balik, dan kill switch. AI tidak pernah menghitung nominal gaji.
- **Slip Gaji & Laporan**: slip gaji dengan tata letak cetak `@media print`, halaman `/my-payslips` mobile-first untuk karyawan, rekap periode/departemen/BPJS/PPh 21, serta ekspor CSV UTF-8 BOM.

## Peran Pengguna

- `ADMIN`: mengelola pengguna, peran, departemen, versi aturan tarif/TER, dan melihat log audit (tidak mengakses gaji maupun menyetujui payroll).
- `HR`: mengelola karyawan, departemen, gaji pokok, tunjangan, absensi, penyesuaian, serta membuat/menghitung/menghapus run payroll.
- `FINANCE`: meninjau hasil run payroll dan laporan, menyetujui/menolak run (bukan penghitung), menandai `PAID`, mengunduh berkas transfer, dan melihat log audit.
- `EMPLOYEE`: melihat slip gaji pribadi (setelah status run `PAID`) dan ringkasan tahun berjalan di `/my-payslips`, serta mengelola profil/password sendiri.

## Arsitektur

- `domain/`: entity, value record model, port (`IFieldCipher`, `repository/*`), domain exception, `PasswordHasher`, dan fungsi murni perhitungan (`PayrollCalculator`, `TaxCalculator`, `BpjsCalculator`, `OvertimeCalculator`, `Rounding`). Tidak bergantung pada Vaadin atau `javax.sql`.
- `usecase/`: orkestrasi aturan bisnis, validasi izin (`Role.can(Permission)`), dan pencatatan `AuditLog` dalam transaksi yang sama.
- `adapter/`: implementasi repository JDBC PostgreSQL dan In-Memory, `SchemaInitializer`, `RuleSeed`, `TerSeedData`, `TokenSigner`, `FieldCipher`, `FileStorage`, `PayrollPresenter`, dan `CsvExporter`.
- `config/` & `framework/`: `AppConfig` (composition root), `SecurityHeadersFilter`, `AuthSession`, serta komponen dan view Vaadin (`framework/view`).

## Prasyarat

- Java 25 (atau JDK kompatibel dengan target bytecode Java 25)
- PostgreSQL 18 (database `pbo2026_cashflow`, dapat diubah lewat `DB_DATABASE` di `.env`)
- Node.js LTS (opsional, hanya untuk menjalankan tooling QA di folder `qa/`)

## Konfigurasi

1. Buat database PostgreSQL kosong bernama `pbo2026_cashflow` (atau sesuai `DB_DATABASE` pada `.env`).
2. Salin `.env.example` menjadi `.env` lalu sesuaikan nilainya (jangan pernah men-commit `.env`):

```env
APP_PORT=8080

DB_CONNECTION=pgsql
DB_HOST=localhost
DB_PORT=5432
DB_DATABASE=pbo2026_cashflow
DB_USERNAME=postgres
DB_PASSWORD=postgres

ROOT_USERNAME=admin
ROOT_PASSWORD=admin

UPLOAD_DIR=uploads

OPENAI_ENDPOINT=https://delcom.org/api/v1
OPENAI_KEY=key
OPENAI_MODEL=nama-model
AI_STREAM=true
AI_MAX_TOKENS=900
AI_RATE_LIMIT=30
AI_CACHE_TTL=600
AI_FEATURES=copilot,risk,readiness,payslip,forecast,import,draft,report
```

Skema tabel dan seed aturan regulasi awal (`RuleSeed` + `TerSeedData`) dibuat otomatis oleh `SchemaInitializer` saat aplikasi dimulai pertama kali.

## Menjalankan Aplikasi

Mode pengembangan (Maven Wrapper):

```powershell
.\mvnw.cmd spring-boot:run
```

Build dan jalankan paket production:

```powershell
.\mvnw.cmd -B -Pproduction clean package
java -jar target\ifs25006-proyek-pbo2026-springboot-0.0.1-SNAPSHOT.jar
```

Buka browser ke `http://localhost:8080` (atau sesuai `APP_PORT` di `.env`) dan login menggunakan akun awal `ROOT_USERNAME` / `ROOT_PASSWORD`.

## Pengujian dan QA

Menjalankan seluruh unit test, golden test, integration test, serta verifikasi JaCoCo 100%:

```powershell
.\mvnw.cmd -B clean verify
```

Menjalankan audit Playwright E2E, `axe-core`, dan Lighthouse terhadap server production yang sedang berjalan (dari folder `qa/`):

```powershell
cd qa
npm install
node run-audits.mjs
```

Dokumentasi regulasi dan hasil uji tersedia di [docs/PAYROLL-RULES.md](docs/PAYROLL-RULES.md), [docs/DECISIONS.md](docs/DECISIONS.md), dan [docs/QA.md](docs/QA.md).

## Catatan Ekspor Bank

Ekspor berkas transfer bank (`CsvExporter`) menggunakan format CSV generik UTF-8 BOM dengan pemisah default `;` (dapat diubah lewat `CSV_DELIMITER`) dan proteksi CSV injection, berisi kolom nomor karyawan, nama pemilik rekening, bank, nomor rekening, jumlah neto, serta berita `Gaji {Bulan Tahun}`. Format spesifik bank tertentu (seperti BCA KlikBisnis atau Mandiri MCM) dapat disesuaikan kemudian pada `CsvExporter`.
