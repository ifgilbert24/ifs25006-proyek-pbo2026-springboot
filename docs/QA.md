# Laporan Verifikasi Kualitas (QA.md)

Dokumen ini merangkum hasil pengujian terukur untuk **Sistem Penggajian Karyawan (Payroll)** sebelum rilis akhir. Seluruh pengujian QA browser, Lighthouse, dan `axe-core` dijalankan terhadap build production (`-Pproduction`) dengan server berjalan di `http://localhost:8085` (termasuk uji persistensi lintas restart menggunakan basis data file H2 `MODE=PostgreSQL`).

## 1. Pengujian Unit, Golden Test, Invarian, dan Coverage JaCoCo

Perintah verifikasi: `.\mvnw.cmd -B clean verify`

- **Total test**: 55 test lulus (0 failures, 0 errors, 0 skipped).
- **Golden test perhitungan payroll**: 13 skenario resmi lulus (TK/0 di bawah ambang TER, K/1 dengan tunjangan tetap dan harian, kategori TER A/B/C, batas upah BPJS Kesehatan & JP, surcharge tanpa NPWP, lembur hari kerja & hari istirahat, potongan alpha, prorata masuk/berhenti tengah bulan, batas rentang TER dan progresif Pasal 17, Desember + bonus/THR besar, saldo awal migrasi tengah tahun, lebih potong Desember/pengembalian, dan rekonsiliasi 12 bulan).
- **Uji invarian dan performa**: 5 uji invarian deterministik lulus; simulasi perhitungan 1 periode untuk 200 karyawan selesai dalam ~24 ms (`PayrollPerformanceTest`, jauh di bawah batas 10 detik).
- **JaCoCo 0.8.14**: 100% (rasio 1.00) untuk semua 5 counter (`INSTRUCTION`, `BRANCH`, `LINE`, `COMPLEXITY`, `METHOD`) pada 111 class di luar pengecualian standar (`**/framework/view/**`, `**/framework/auth/**`).

## 2. Audit Aksesibilitas (`axe-core`) WCAG 2.2 AA

Dijalankan oleh `qa/run-audits.mjs` dengan tag `wcag2a`, `wcag2aa`, `wcag21a`, `wcag21aa`, `wcag22aa`:

| Rute | Halaman | Pelanggaran |
| :--- | :--- | :--- |
| `/login` | Halaman Masuk | 0 violations |
| `/` | Beranda HR | 0 violations |
| `/employees` | Daftar Karyawan | 0 violations |
| `/payroll` | Daftar Run Payroll | 0 violations |
| `/my-payslips` | Slip Saya (Karyawan) | 0 violations |

## 3. Audit Lighthouse (Build Production)

Laporan lengkap tersimpan di `qa/reports/qa-summary.json` serta berkas HTML/JSON per rute di `qa/reports/`.

### Desktop (`formFactor: desktop`)

| Rute | Performance | Accessibility | Best Practices | SEO |
| :--- | :--- | :--- | :--- | :--- |
| `/login` | 99 | 100 | 100 | 100 |
| `/` | 99 | 100 | 100 | 100 |
| `/employees` | 98 | 100 | 100 | 100 |
| `/payroll` | 99 | 100 | 100 | 100 |
| `/my-payslips` | 99 | 100 | 100 | 100 |

### Mobile (`formFactor: mobile`, simulasi Slow 4G)

| Rute | Performance | Accessibility | Best Practices | SEO |
| :--- | :--- | :--- | :--- | :--- |
| `/login` | 79 | 100 | 100 | 100 |
| `/` | 79 | 100 | 100 | 100 |
| `/employees` | 80 | 100 | 100 | 100 |
| `/payroll` | 77 | 100 | 100 | 100 |
| `/my-payslips` | 79 | 100 | 100 | 100 |

Catatan: pada profil Desktop seluruh halaman mencapai Performance 98-99, Accessibility 100, Best Practices 100, dan SEO 100 (`CLS = 0`). Pada simulasi Mobile Slow 4G, Accessibility/Best Practices/SEO mencapai 100/100/100 dan `CLS = 0`, sedangkan Performance berada di 77-80 akibat waktu unduh dan parsing bundle Client-Side Rendering bawaan Vaadin 25 Flow di jaringan Slow 4G (lihat `docs/DECISIONS.md` bagian 9).

## 4. Uji E2E Playwright, Responsivitas, Header Keamanan, dan Persistensi Restart

- **Alur E2E lengkap (Playwright)**: Admin membuat akun HR dan Finance -> Finance mengganti password awal -> HR mengganti password wajib di `/profile` -> HR membuat departemen, karyawan + akun `EMPLOYEE`, mengisi hadir penuh, membuat dan menghitung run payroll -> Finance menyetujui dan menandai dibayar -> Karyawan mengganti password dan membuka `/my-payslips`. Seluruh alur lulus tanpa error.
- **Responsivitas (`360px`, `768px`, `1280px`)**: 0 horizontal overflow di ketiga viewport pada rute `/login`, `/`, `/employees`, `/payroll`, dan `/my-payslips` (`qa/reports/*-{360,768,1280}.png`).
- **Console error browser**: 0 errors.
- **Header keamanan HTTP (`http://localhost:8085/login` & `/robots.txt`)**:
  - `X-Content-Type-Options: nosniff`
  - `X-Frame-Options: DENY`
  - `Referrer-Policy: strict-origin-when-cross-origin`
  - `Permissions-Policy: camera=(), microphone=(), geolocation=()`
  - `Cache-Control: no-store` untuk respons dokumen/UIDL dan HTTP `200` pada `/robots.txt`.
- **Persistensi lintas restart server**: Server produksi dimulai ulang terhadap berkas DB yang sama via `PropertiesLauncher`, lalu Playwright login ulang sebagai `admin`: halaman `/users` menampilkan akun persisten (`Rina QA`, `Budi QA`) dan `/audit` menampilkan 90 sel jejak audit tersimpan dengan 0 console error.

## 5. Checklist Antislop Delivery Gate

- **Correctness**: PASS (55 unit/integration test + 13 golden test + 5 invarian lulus; JaCoCo 100%; E2E & persistensi lintas restart lulus).
- **Security**: PASS (cookie HMAC-SHA256, password SHA-256 bersalt, account lockout 5x/15m, enkripsi AES-256-GCM NIK/NPWP/rekening, header keamanan aktif, RBAC di use case + view, 0 secret ter-commit).
- **Accessibility**: PASS (`axe-core` WCAG 2.2 AA 0 pelanggaran dan Lighthouse Accessibility 100 pada 5 rute).
- **Responsiveness & Visual**: PASS (0 horizontal overflow di 360/768/1280 px, angka tabular rata kanan, tokens CSS di `styles.css`, 0 console errors).
- **Docs & Repo Hygiene**: PASS (`docs/PAYROLL-RULES.md`, `docs/DECISIONS.md`, `docs/QA.md`, `README.md` lengkap tanpa em dash; working tree bersih dari `.env`, `target/`, `uploads/`, `qa/node_modules/`, `qa/reports/`).
