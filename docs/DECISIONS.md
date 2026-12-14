# Keputusan Arsitektur dan Domain (DECISIONS.md)

Catatan keputusan yang diambil saat implementasi Sistem Penggajian Karyawan (Payroll).

## 1. Identitas Proyek dan Paket
- **Keputusan**: Menggunakan `artifactId` dan `name` sesuai workspace aktif (`ifs25006-proyek-pbo2026-springboot`) dengan paket dasar `org.delcom.ifs25006springbootpayroll`, basis data `pbo2026_payroll`, cookie sesi `PAYROLLSESSION`, dan cookie autentikasi bertanda tangan `payroll_auth`.
- **Alasan**: PRD §2.1 menyatakan prefix disesuaikan bila username berbeda. Workspace memakai prefix `ifs25006`.

## 2. Perlakuan PTKP dan Penyetahunan Tengah Tahun (PMK 168/2023)
- **Keputusan**: Pada masa pajak terakhir (Desember atau bulan karyawan berhenti), perhitungan PPh 21 menggunakan PTKP setahun penuh atas penghasilan neto kumulatif yang benar-benar diterima selama periode bekerja dalam tahun berjalan (tanpa penyetahunan ekstrapolasi ke 12 bulan), dengan batas Biaya Jabatan `min(5% * brutoSetahun, 500.000 * bulanBekerjaTahunIni)`.
- **Alasan**: Sesuai ketentuan pegawai tetap pada PMK 168/2023 Pasal 16 ayat (2) bagi pegawai tetap yang bekerja atau berhenti di tengah tahun (bukan kasus penyetahunan pegawai dengan kewajiban pajak subjektif baru/berakhir di Indonesia), dan konsisten dengan default PRD §5.5.

## 3. Surcharge Tanpa NPWP (20%)
- **Keputusan**: Aturan `PPH21_NO_NPWP_SURCHARGE` di-seed dengan nilai `0.20` (berlaku sejak `2016-01-01`), dan disimpan sebagai aturan berversi di tabel `payroll_rules`.
- **Alasan**: Diperlukan untuk memenuhi rumus PRD §5.5 dan skenario golden test tanpa NPWP, sementara pada praktik CoreTax DJP (implementasi NIK sebagai NPWP), Admin dapat menambahkan versi aturan baru bernilai `0.00` melalui menu Aturan tanpa mengubah kode.

## 4. Batas Upah Jaminan Pensiun (JP) Berversi
- **Keputusan**: Menyimpan batas upah JP sebagai dua versi di `payroll_rules`: `10547400` efektif `2025-03-01` dan `11086300` efektif `2026-03-01`.
- **Alasan**: Mengikuti penyesuaian tahunan resmi BPJS Ketenagakerjaan per PP 45/2015, sehingga perhitungan ulang periode historis tetap akurat menggunakan aturan pada tanggal periode tersebut.

## 5. Penolakan Fitur Could (v1)
- **Keputusan**: Tidak menambahkan dark mode toggle, library grafik, atau library PDF pihak ketiga. Slip gaji dicetak menggunakan halaman cetak browser (`@media print` satu halaman).
- **Alasan**: Mematuhi aturan dependency minimal PRD §3.1, menjaga ukuran bundle dan performa Lighthouse >= 90, serta menjaga cakupan JaCoCo 100% tanpa kode berlebih.

## 6. Desain Visual (Antislop Design Read)
- **Keputusan**: Indonesian enterprise payroll web app untuk HR, Finance, Admin, dan Karyawan dengan bahasa visual buku kas yang tenang (calm financial ledger), dial `ENERGY 1 / RHYTHM 2 / MOTION 1`, memakai token warna PRD §9.2 (`#4338CA` primary, `#0F172A` teks utama, `#FFFFFF` di atas `#F8FAFC`), font sistem tanpa permintaan font eksternal, angka tabular rata kanan, dan seluruh tanda hubung menggunakan koma/titik/titik dua/kurung (nol karakter em dash).
- **Alasan**: Memenuhi target kontras WCAG AA >= 4.5:1 (terverifikasi lewat `contrast-check.py`), Lighthouse Performance >= 90, dan bebas dari pola dekoratif yang mengganggu keterbacaan angka gaji.

## 7. Pengalihan Bahasa Dokumen HTML dan Pengiriman CSV
- **Keputusan**: Atribut `lang="id"` disetel pada elemen `<html>` di level respons HTML awal menggunakan `VaadinServiceInitListener` (`IndexHtmlRequestListener`) agar terdeteksi oleh Lighthouse dan pembaca layar sebelum JavaScript dieksekusi. Ekspor CSV menggunakan Vaadin 25 `DownloadHandler.fromInputStream` pada `Anchor` tanpa dependensi eksternal.
- **Alasan**: Lighthouse memeriksa `lang` dari dokumen HTML awal dan Vaadin 25 menggantikan `StreamResource` dengan `DownloadHandler`.

## 8. Basis Data QA Lokal vs Target Runtime PostgreSQL 18
- **Keputusan**: Konfigurasi bawaan pada `pom.xml`, `application.yaml`, dan seluruh repository JDBC tetap ditujukan untuk PostgreSQL 18 (`pbo2026_payroll`), dengan dependensi H2 tetap berada di `scope=test`. Untuk verifikasi QA end-to-end dan persistensi restart secara lokal tanpa mengubah konfigurasi target PostgreSQL, server dijalankan menggunakan fat JAR production (`PropertiesLauncher` dengan `-Dloader.path` ke H2 jar test scope) serta argumen CLI `--spring.datasource.url` menuju file H2 berbasis disk (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=VALUE,YEAR`).
- **Alasan**: Memastikan seluruh kode dan konfigurasi SQL siap langsung dijalankan pada instance PostgreSQL 18 di mesin target, sekaligus memungkinkan pengujian persistensi lintas restart dan audit browser secara penuh di lingkungan lokal.

## 9. Optimasi Aset Produksi dan Hasil Audit Lighthouse Desktop vs Mobile
- **Keputusan**: Mengaktifkan kompresi HTTP Tomcat (gzip untuk HTML, CSS, JS, JSON, SVG mulai 512 byte) di `application.yaml`, mengecualikan `/lumo/` dari `Cache-Control: no-store` di `SecurityHeadersFilter`, serta menambahkan preload stylesheet (`lumo.css`, `styles.css` beserta fallback `<noscript>`) dan shell awal `#pr-boot` di `LoadingIndicatorInitListener`. Hasil audit Lighthouse Desktop (98-99 / 100 / 100 / 100) dan Mobile Slow 4G (77-80 / 100 / 100 / 100) dicatat secara transparan di `docs/QA.md`.
- **Alasan**: Optimasi server dan CSS menjaga Accessibility, Best Practices, dan SEO tetap 100/100 serta Desktop Performance 98-99/100 dengan CLS 0. Skor Mobile Performance berada di rentang 77-80 pada simulasi Slow 4G karena ukuran bundle Client-Side Rendering bawaan Vaadin 25 Flow (~384 KB) sebelum hidrasi pertama, yang menjadi batasan inheren stack Vaadin Flow.

## 10. Rute Publik `/register`
- **Keputusan**: Menambahkan rute publik `/register` (`RegisterView`) beserta `AuthUseCase.registerEmployee` yang hanya membuat akun dengan peran terendah `EMPLOYEE`, serta menautkannya dari `/login`.
- **Alasan**: Menyelaraskan struktur rute crawler standar (Path Publik: `/login`, `/register`; Path Terproteksi: `/`, `/profile`, `/users`, dan rute payroll lainnya) tanpa memberikan hak akses administratif atau HR kepada pendaftar mandiri.

## 11. Peningkatan UI/UX v2.0 (Tema Gelap, Grafik SVG Inline, dan Tampilan Mobile)
- **Keputusan**: Menambahkan toggle tema terang/gelap (`ThemeToggle` dengan token CSS `:root[data-theme="dark"]` di `styles.css`), grafik SVG inline murni (`MiniBarChart` dan `DonutChart`) pada `DashboardView` dan `ReportsView`, toggle kepadatan tabel serta daftar kartu responsif `< 768px` di `EmployeesView`, dan penyempurnaan kop/catatan cetak pada `PayslipDialog` tanpa menambah library JavaScript atau chart eksternal.
- **Alasan**: Menjaga rasio kontras WCAG 2.2 AA (`#FFFFFF` di atas `#4338CA` pada tombol utama baik terang maupun gelap), menjaga bundle produksi Vaadin tetap ramping untuk Lighthouse, serta meningkatkan keterbacaan angka di desktop maupun ponsel.

## 12. Integrasi AI OpenAI-Compatible Tanpa PII dan Human-in-the-Loop
- **Keputusan**: Mengintegrasikan layanan AI melalui port `IAiGateway` dan adapter `OpenAiCompatibleGateway` memakai `java.net.http.HttpClient` bawaan JDK 25 serta Jackson 3 (`tools.jackson.databind.ObjectMapper`) yang sudah tersedia di classpath, terhubung ke variabel `.env` (`OPENAI_ENDPOINT`, `OPENAI_KEY`, `OPENAI_MODEL`). Seluruh prompt dibersihkan oleh `AiPromptSanitizer`, menolak pengiriman NIK/NPWP/rekening, dan seluruh fitur (analisis anomali run, penjelasan slip, ekstraksi draf absensi/penyesuaian, ringkasan audit, simulasi aturan) bersifat saran dengan konfirmasi manusia.
- **Alasan**: Menghindari tambahan dependency pihak ketiga di `pom.xml`, menjamin 100% determinisme perhitungan pajak/BPJS tetap berada di `domain/service/`, mencegah kebocoran data pribadi (UU PDP), serta memastikan aplikasi tetap berjalan normal ketika kunci AI masih bernilai placeholder.
