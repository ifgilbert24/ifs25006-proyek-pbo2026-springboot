# PRD v2.0 - Peningkatan Tampilan (UI/UX) dan Integrasi AI
Sistem Penggajian Karyawan (Payroll) · Stack: Java 25, Spring Boot 4.1.2, Vaadin 25.3.4, JDBC + PostgreSQL, Clean Architecture

## 0. Ringkasan Eksekutif & Tujuan
Dokumen ini melanjutkan PRD v1.0 untuk membawa aplikasi Payroll yang sudah berjalan (`ifs25006-proyek-pbo2026-springboot`) ke level produk modern dengan dua fokus utama:
1. **Peningkatan Tampilan (UI/UX)**: memperhalus hirarki visual, keterbacaan angka keuangan, dukungan mode gelap (dark mode), visualisasi data ringan berbasis SVG inline, serta pengalaman mobile-first yang konsisten tanpa mengorbankan skor Lighthouse dan aksesibilitas WCAG 2.2 AA.
2. **Integrasi AI (OpenAI-compatible via `.env`)**: menghadirkan asisten AI kontekstual untuk HR, Finance, Karyawan, dan Admin dengan prinsip **human-in-the-loop**, **determinisme hitung tetap di domain**, dan **perlindungan data pribadi (UU PDP)**.

## 1. Batasan Arsitektur & Prinsip Wajib
Aturan inti dari v1.0 tetap berlaku penuh:
1. **Ketepatan hitung tidak boleh digantikan AI**: seluruh kalkulasi gaji, lembur, BPJS, dan PPh 21 tetap 100% deterministik di `PayrollCalculator`, `TaxCalculator`, `BpjsCalculator`, dan `OvertimeCalculator`. AI hanya bersifat *advisory* (penjelas, peringkas, pembuat draf, atau pendeteksi anomali).
2. **Zero PII Leakage ke LLM**: NIK, NPWP, nomor rekening bank, kata sandi, dan token tidak boleh pernah dikirim ke endpoint AI eksternal. Identitas karyawan disamarkan memakai nomor karyawan (`EMP-0001`) atau inisial/peran.
3. **Tanpa bloat dependency**: komunikasi ke API AI menggunakan `java.net.http.HttpClient` bawaan JDK 25 dan `tools.jackson.databind.ObjectMapper` (Jackson 3 yang sudah ada di classpath Spring Boot 4). Tidak perlu menambah Spring AI, library chart pihak ketiga, atau React/Tailwind.
4. **Clean Architecture & JaCoCo 100%**:
   - Port `IAiGateway` dan model request/response hidup di `domain/port/` dan `domain/model/`.
   - Use case AI hidup di `usecase/AiAssistantUseCase.java` dan wajib 100% tercakup unit test (dengan fake/stub `IAiGateway`).
   - Implementasi HTTP adapter hidup di `adapter/ai/OpenAiCompatibleGateway.java` dan diuji dengan mock server / `HttpClient` test agar tetap mencapai JaCoCo 100%.
5. **Graceful Degradation**: bila `OPENAI_KEY` kosong, bernilai placeholder (`key`), atau server AI tidak terjangkau/timeout, seluruh fitur payroll inti tetap berjalan normal dan panel AI menampilkan status nonaktif yang jelas.
6. **Kualitas QA**: `./mvnw.cmd verify` tetap hijau dengan JaCoCo 100%, `axe-core` 0 pelanggaran, dan Lighthouse memenuhi target (`90+ / 100 / 95+ / 100` desktop, tanpa penurunan aksesibilitas/SEO/Best Practices di mobile).

---

## 2. Peningkatan Tampilan (UI/UX)

### 2.1 Audit Masalah Tampilan Saat Ini & Target Perbaikan
| Area | Kondisi v1.0 | Target Peningkatan v2.0 |
|---|---|---|
| Hirarki & Permukaan | Kartu seragam dengan border datar (`--pr-border`) | Lapisan permukaan jelas (elevation halus, header kartu terstruktur, pemisah visual metrik utama vs sekunder) |
| Tema & Kenyamanan Mata | Hanya mode terang | Dukungan **Light / Dark Mode** berbasis CSS tokens (`[data-theme="dark"]`) dengan toggle di header & preferensi tersimpan |
| Visualisasi Data | Angka statis di `StatCard` dan tabel | Grafik **SVG inline** (tren biaya gaji 6-12 bulan di `DashboardView` & komposisi gaji/potongan di `ReportsView`) tanpa library eksternal |
| Kepadatan Tabel | Satu ukuran baris tetap | Toggle kepadatan tabel (**Ringkas / Nyaman**) untuk layar desktop pada `EmployeesView`, `AttendanceView`, dan `PayrollRunDetailView` |
| Pengalaman Mobile | Grid tersembunyi sebagian | Tampilan kartu ringkas (*responsive card list*) untuk layar `< 768px` pada `PayslipsView`, `PayrollRunsView`, dan `EmployeesView` |
| Umpan Balik Proses | Loading bar global standar | Skeleton/shimmer ringan untuk panel AI dan status langkah yang lebih ekspresif di `RunStepper` |
| Cetak Slip Gaji | Tata letak dasar | Kop perusahaan lebih rapi, garis potong tanda tangan/verifikasi digital, dan tata letak `@media print` satu halaman A4 |

### 2.2 Spesifikasi Design System (`styles.css`)
Pembaruan pada `src/main/resources/META-INF/resources/styles.css`:
1. **Token Tema Gelap (`:root[data-theme="dark"]`)**:
   - `--pr-bg`: `#0B1120`, `--pr-surface`: `#111827`, `--pr-surface-elevated`: `#1E293B`
   - `--pr-ink`: `#F8FAFC`, `--pr-muted`: `#94A3B8`, `--pr-border`: `#1F2937`
   - `--pr-primary`: `#6366F1` (tetap menjaga rasio kontras teks >= 4.5:1 di atas permukaan gelap)
   - Badge status (`DRAFT`, `CALCULATED`, `APPROVED`, `PAID`, `ERROR`) menyesuaikan latar transparan gelap dengan teks cerah kontras tinggi.
2. **Komponen Baru / Diperbarui (`framework/view/component/`)**:
   - `ThemeToggle`: tombol di `MainLayout` navbar dengan `aria-label`, menyimpan pilihan ke `localStorage` (`pr-theme`), default mengikuti `prefers-color-scheme`.
   - `MiniBarChart` & `DonutChart`: komponen Vaadin `Div`/`Html` yang merender `<svg role="img" aria-label="...">` untuk tren biaya bulanan dan komposisi gaji (Neto vs BPJS vs PPh 21), lengkap dengan legenda teks agar tidak bergantung pada warna saja.
   - `AiInsightCard`: kartu khusus hasil AI dengan badge `"Dibantu AI"`, tombol muat ulang, status loading skeleton, dan catatan *"Hasil AI bersifat saran, periksa sebelum mengambil keputusan."*
3. **Aksesibilitas Wajib**:
   - Semua kontras pasangan warna mode terang dan mode gelap wajib lolos `axe-core` (0 pelanggaran).
   - `prefers-reduced-motion: reduce` menonaktifkan animasi transisi dan shimmer skeleton.
   - Touch target >= 44px pada perangkat `pointer: coarse`.

---

## 3. Integrasi AI (OpenAI-Compatible)

### 3.1 Konfigurasi Lingkungan (`.env` & `application.yaml`)
Menyelaraskan langsung dengan variabel yang sudah ada di `.env`:
```env
OPENAI_ENDPOINT=https://delcom.org/api/v1
OPENAI_KEY=key
OPENAI_MODEL=nama-model
```
Tambahkan konfigurasi opsional di `application.yaml` di bawah `app.ai`:
```yaml
app:
  ai:
    endpoint: ${OPENAI_ENDPOINT:}
    api-key: ${OPENAI_KEY:}
    model: ${OPENAI_MODEL:}
    timeout-seconds: ${AI_TIMEOUT_SECONDS:20}
    enabled: ${AI_ENABLED:true}
```
Aturan aktif: AI dianggap siap pakai bila `app.ai.enabled=true`, `endpoint` tidak kosong, `model` tidak kosong dan bukan placeholder `nama-model`, serta `api-key` tidak kosong dan bukan placeholder `key`.

### 3.2 Fitur AI yang Dibangun (4 Fitur Inti)

#### Fitur 1: AI Pemeriksa Anomali & Ringkasan Run (`PayrollRunDetailView`)
- **Pengguna**: HR & Finance (`Permission.VIEW_PAYROLL_RUNS`).
- **Pemicu**: Tombol **"Analisis Anomali (AI)"** pada halaman detail run berstatus `CALCULATED` atau `APPROVED`.
- **Input ke AI (Tanpa PII)**:
  - Periode run, jumlah karyawan, total bruto, potongan, PPh 21, neto, biaya perusahaan.
  - Perbandingan persentase terhadap run sebelumnya (jika ada).
  - Daftar anomali statistik yang sudah dihitung secara deterministik di Java terlebih dahulu (mis. karyawan `EMP-0004` naik bruto >30%, jam lembur tinggi, `netPay < 0`, atau perubahan jumlah karyawan).
- **Output AI**:
  - Ringkasan eksekutif 2-3 kalimat dalam Bahasa Indonesia.
  - Poin temuan prioritas yang perlu dicek Finance sebelum klik `Setujui payroll`.

#### Fitur 2: AI Penjelas Slip Gaji (`PayslipDialog` / `PayslipsView`)
- **Pengguna**: Semua peran yang berhak melihat slip terkait (`EMPLOYEE` untuk slip sendiri, `HR`/`FINANCE` untuk slip karyawan).
- **Pemicu**: Tombol **"Jelaskan Slip Ini (AI)"** di dalam `PayslipDialog`.
- **Input ke AI (Tanpa PII)**:
  - Periode, metode pajak (`TER` atau `ANNUAL`), status PTKP (mis. `K/1`), status NPWP (`true/false`).
  - Rincian baris angka (`BASIC`, `ALLOWANCE_*`, `OVERTIME`, `ABSENCE`, `BPJS_*`, `PPH21`, `netPay`). Nama karyawan dan nomor rekening tidak dikirim.
- **Output AI**:
  - Penjelasan ramah dalam Bahasa Indonesia tentang mengapa gaji bersih bernilai sekian, bagaimana potongan BPJS dihitung, dan mengapa PPh 21 memakai metode TER atau penyesuaian tahunan Desember.

#### Fitur 3: AI Asisten Input Absensi & Penyesuaian dari Teks Bebas (`AttendanceView` & `AdjustmentsView`)
- **Pengguna**: HR (`Permission.MANAGE_ATTENDANCE` / `Permission.MANAGE_ADJUSTMENTS`).
- **Pemicu**: Dialog **"Impor dari Catatan Teks (AI)"** di `AttendanceView` atau `AdjustmentsView`.
- **Alur Human-in-the-Loop**:
  1. HR menempelkan catatan teks bebas, misalnya: `"EMP-0001 hadir 20 hari, sakit 2 hari, lembur hari kerja 3.5 jam; EMP-0002 bonus proyek 1500000 kena pajak"`.
  2. AI mengembalikan JSON terstruktur berisi daftar usulan absensi atau penyesuaian.
  3. UI menampilkan tabel pratinjau (*preview*) lengkap dengan validasi domain (`ValidationException` dicek sebelum simpan).
  4. HR dapat mengedit atau membatalkan baris mana pun, lalu menekan **"Simpan Terpilih"**. Tidak ada data yang tersimpan otomatis tanpa konfirmasi HR.

#### Fitur 4: AI Peringkas Jejak Audit & Dampak Aturan (`AuditLogView` & `RulesView`)
- **Pengguna**: Admin & Finance (`Permission.VIEW_AUDIT`), Admin/HR/Finance (`Permission.VIEW_RULES`).
- **Pemicu**:
  - Di `AuditLogView`: tombol **"Ringkas Aktivitas (AI)"** untuk merangkum log yang sedang difilter (aksi, jumlah, pelaku, tanpa data sensitif).
  - Di `RulesView`: tombol **"Simulasikan Dampak (AI)"** saat Admin meninjau perubahan tarif/batas aturan baru.

### 3.3 Keamanan, Audit, & Batasan Rate
1. **Audit Trail**: setiap pemanggilan AI yang memproses data payroll atau membuat draf dicatat di `AuditLog` (`AuditAction.AI_ASSIST_USED`) berisi aktor, fitur AI yang dipanggil, dan periode/entitas (tanpa menyimpan isi prompt mentah bila memuat konteks sensitif).
2. **Sanitasi Prompt**: `AiPromptSanitizer` di `domain/service/` memastikan tidak ada pola 16 digit NIK/NPWP/rekening yang lolos ke payload HTTP.
3. **Timeout & Fallback**: timeout default 20 detik, tanpa retry agresif yang memblokir thread UI. Pemanggilan AI dijalankan asinkron atau melalui indikator loading agar UI Vaadin tetap responsif.

---

## 4. Rencana Implementasi Bertahap (Milestones)

| Milestone | Ruang Lingkup | Kriteria Selesai |
|---|---|---|
| **M9 - Design System & Dark Mode** | Pembaruan `styles.css` (token dark mode, tipografi, densitas tabel), `ThemeToggle` di `MainLayout`, perbaikan tampilan `LoginView` & `RegisterView` | Toggle tema berjalan mulus, 0 console error, `axe-core` 0 pelanggaran di light & dark mode |
| **M10 - Visualisasi SVG & Mobile Polish** | Komponen `MiniBarChart` & `DonutChart`, pembaruan `DashboardView`, `ReportsView`, responsive card list `< 768px`, penyempurnaan cetak `PayslipDialog` | Tidak ada horizontal overflow di 360px/768px/1280px, Lighthouse tetap memenuhi target |
| **M11 - Fondasi AI & Gateway** | `IAiGateway`, `AiPromptSanitizer`, `AiAssistantUseCase`, `OpenAiCompatibleGateway`, wiring `app.ai.*` di `AppConfig`, unit test lengkap | `./mvnw.cmd verify` hijau, JaCoCo 100%, pengujian kondisi AI aktif/nonaktif/error/timeout lulus |
| **M12 - Integrasi Fitur AI di UI & QA Akhir** | `AiInsightCard`, fitur AI di `PayrollRunDetailView`, `PayslipDialog`, `AttendanceView`/`AdjustmentsView`, `AuditLogView`; update `docs/DECISIONS.md` & `qa/run-audits.mjs` | Skenario E2E Playwright + Lighthouse + `axe-core` lulus, working tree bersih |

---

## 5. Kriteria Penerimaan (Acceptance Criteria)
1. **Visual & Tema**: Seluruh halaman utama (`/login`, `/register`, `/`, `/employees`, `/attendance`, `/adjustments`, `/payroll`, `/payroll/:id`, `/my-payslips`, `/reports`, `/rules`, `/audit`, `/users`, `/profile`) tampil konsisten pada mode terang dan mode gelap dengan rasio kontras >= 4.5:1.
2. **Keandalan AI**:
   - Aplikasi tetap dapat dijalankan dan diuji penuh ketika `OPENAI_KEY=key` (mode nonaktif aman).
   - Ketika endpoint OpenAI-compatible aktif, keempat fitur AI mengembalikan hasil terstruktur/terformat tanpa membocorkan NIK, NPWP, atau nomor rekening.
3. **Kualitas Kode & Test**:
   - `./mvnw.cmd verify` lulus 100% (unit test + Karibu UI test).
   - JaCoCo tetap **100%** untuk seluruh paket di luar `**/framework/view/**` dan `**/framework/auth/**`.
   - `qa/run-audits.mjs` mencatat `0` pelanggaran `axe-core` dan skor Lighthouse sesuai target.
