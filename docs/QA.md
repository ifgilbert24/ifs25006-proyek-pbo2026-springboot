# Laporan Verifikasi Kualitas (QA.md)

Dokumen ini merangkum hasil pengujian terukur untuk **Sistem Penggajian Karyawan (Payroll)** setelah implementasi **PRD v3.0 (Redesain Frontend Premium dan AI Copilot)**. Seluruh pengujian QA browser, Lighthouse, dan `axe-core` dijalankan terhadap build production (`-Pproduction`) pada `http://localhost:8085` menggunakan berkas DB file H2 `MODE=PostgreSQL` dengan `OPENAI_KEY=key` untuk memverifikasi degradasi anggun.

## 1. Pengujian Unit, Golden Test, Invarian, dan Coverage JaCoCo

Perintah verifikasi: `.\mvnw.cmd -B verify`

- **Total test**: 69 test lulus (0 failures, 0 errors, 0 skipped), mencakup golden test, invarian, performa, integrasi JDBC/SQL error, AI v2 gateway (SSE, retry, circuit breaker, health), AI Copilot (golden query lintas peran, prompt injection, isolasi data karyawan, zero PII, generator data contoh), dan Karibu UI flow across seluruh view termasuk `/ai-status`, Command Palette, dan Copilot drawer.
- **Golden test perhitungan payroll**: 13 skenario resmi lulus (TK/0 di bawah ambang TER, K/1 dengan tunjangan tetap dan harian, kategori TER A/B/C, batas upah BPJS Kesehatan & JP, surcharge tanpa NPWP, lembur hari kerja & hari istirahat, potongan alpha, prorata masuk/berhenti tengah bulan, batas rentang TER dan progresif Pasal 17, Desember + bonus/THR besar, saldo awal migrasi tengah tahun, lebih potong Desember/pengembalian, dan rekonsiliasi 12 bulan).
- **Uji invarian dan performa**: 5 uji invarian deterministik lulus; simulasi perhitungan 1 periode untuk 200 karyawan selesai jauh di bawah batas 10 detik (`PayrollPerformanceTest`).
- **JaCoCo 0.8.14**: 100% (rasio 1.00) untuk `INSTRUCTION`, `BRANCH`, dan `LINE` pada seluruh 161 class di luar pengecualian UI standar (`**/framework/view/**`, `**/framework/auth/**`).

## 2. Audit Aksesibilitas (`axe-core`) WCAG 2.2 AA & Best Practice (Tema Terang & Gelap)

Dijalankan oleh `qa/run-audits.mjs` dengan tag `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa`, dan `best-practice` (termasuk aturan `region` landmark) pada mode terang dan gelap (`[data-theme="dark"]`):

| Rute | Halaman | Mode Terang | Mode Gelap |
| :--- | :--- | :--- | :--- |
| `/login` | Halaman Masuk (Hero Dua Kolom) | 0 violations | 0 violations |
| `/register` | Pendaftaran Karyawan Mandiri | 0 violations | 0 violations |
| `/ai-status` | Pusat Status AI (Admin) | 0 violations | 0 violations |
| `/profile` | Profil & Keamanan Akun | 0 violations | 0 violations |
| `/users` | Manajemen Pengguna (Admin) | 0 violations | 0 violations |
| `/` | Beranda HR (KPI, Ring, Stepper, Tren) | 0 violations | 0 violations |
| `/employees` | Daftar Karyawan (Avatar & Filter Chips) | 0 violations | 0 violations |
| `/payroll` | Daftar Run Payroll | 0 violations | 0 violations |
| `/my-payslips` | Slip Saya (Karyawan) | 0 violations | 0 violations |

## 3. Audit Lighthouse (Build Production)

Laporan lengkap tersimpan di `qa/reports/qa-summary.json` (folder gitignored).

### Desktop (`formFactor: desktop`)

| Rute | Performance | Accessibility | Best Practices | SEO |
| :--- | :--- | :--- | :--- | :--- |
| `/login` | 99 | 100 | 100 | 100 |
| `/` | 99 | 100 | 100 | 100 |
| `/employees` | 99 | 100 | 100 | 100 |
| `/payroll` | 99 | 100 | 100 | 100 |
| `/my-payslips` | 99 | 100 | 100 | 100 |

### Mobile (`formFactor: mobile`, simulasi Slow 4G)

| Rute | Performance | Accessibility | Best Practices | SEO |
| :--- | :--- | :--- | :--- | :--- |
| `/login` | 79 | 100 | 100 | 100 |
| `/` | 79 | 100 | 100 | 100 |
| `/employees` | 79 | 100 | 100 | 100 |
| `/payroll` | 80 | 100 | 100 | 100 |
| `/my-payslips` | 80 | 100 | 100 | 100 |

Catatan: pada profil Desktop seluruh rute mencapai Performance 99, Accessibility 100, Best Practices 100, dan SEO 100 (`CLS = 0`). Pada simulasi Mobile Slow 4G, Accessibility/Best Practices/SEO mencapai 100/100/100 dan `CLS = 0`, `uses-long-cache-ttl` mencapai skor 1 (0 resource tak ter-cache untuk `/VAADIN/build/*` berkat `Cache-Control: public, max-age=31536000, immutable`), sedangkan Performance berada di rentang 79-80 (sesuai baseline 77-80 pada `docs/DECISIONS.md` bagian 9 akibat ukuran bundle awal Vaadin 25 Flow CSR).

## 4. Uji E2E Playwright, Responsivitas, dan Header Keamanan

- **Alur E2E lengkap (Playwright)**: Uji `/login` & `/register` -> gagal login generik -> Admin cek `/ai-status` (`#ai-ping-btn`), buka/tutup Command Palette (`#cmd-palette-btn`), buka/tutup drawer Copilot AI (`#ai-copilot-toggle`), buat akun HR & Finance -> ganti kata sandi awal -> HR tambah departemen, karyawan + akun, absensi penuh, buat & hitung run payroll -> Finance setujui & tandai dibayar -> Karyawan ganti kata sandi dan buka `/my-payslips`. Seluruh alur lulus.
- **Responsivitas (`360px`, `768px`, `1280px`)**: 0 horizontal overflow di ketiga viewport pada seluruh 9 rute yang diaudit.
- **Console error browser**: 0 errors.

## 5. Checklist Delivery Gate

- **Correctness**: PASS (69 test lulus; JaCoCo 100% pada 161 class; E2E Playwright lulus).
- **Security & Privacy**: PASS (cookie HMAC-SHA256, lockout 5x/15m, enkripsi AES-256-GCM, header keamanan aktif, zero PII ke AI, prompt-injection delimiter & whitelist executor, 0 secret ter-commit).
- **Accessibility**: PASS (`axe-core` WCAG 2.2 AA + `best-practice` 0 pelanggaran di 18 uji terang/gelap dan Lighthouse Accessibility 100).
- **Responsiveness & Visual**: PASS (0 horizontal overflow di 360/768/1280 px, angka tabular rata kanan, tokens CSS terpusat di `styles.css`, 0 console errors).
- **Docs & Repo Hygiene**: PASS (seluruh dokumen diperbarui tanpa em dash; `.env`, `target/`, `uploads/`, `qa/node_modules/`, dan `qa/reports/` diabaikan dari Git).
