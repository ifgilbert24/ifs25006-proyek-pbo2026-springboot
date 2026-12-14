# PRD v3.0: Redesain Frontend Premium dan AI Copilot
Sistem Penggajian Karyawan (Payroll) · `ifs25006-proyek-pbo2026-springboot` · Java 25, Spring Boot 4.1.2, Vaadin 25.3.4, JDBC PostgreSQL, Clean Architecture
Versi 3.0 · Disusun 14 Desember 2026 · Melanjutkan `docs/PRD-UI-AI.md` (v2.0)

## 1. Ringkasan Eksekutif
Aplikasi sudah kuat di sisi domain: perhitungan PPh 21 TER, BPJS, lembur, maker-checker, audit append-only, dan cakupan JaCoCo 100%. Dokumen ini mengangkat pengalaman pakai ke level produk modern dan menjadikan AI sebagai asisten yang terasa di setiap alur kerja, bukan sekadar tombol tambahan.

Dua pilar:
1. **Redesain frontend**: dari gaya buku kas minimalis menjadi fintech modern yang hangat dan terpercaya: palet lebih hidup, ikon konsisten, sidebar profesional yang dapat diciutkan, Command Palette (`Ctrl/Cmd + K`), dashboard berbasis peran, microinteraction, dan layar kosong/loading yang dirancang, tetap lolos WCAG 2.2 AA.
2. **AI Payroll Copilot**: dari fitur satu-tembakan menjadi asisten percakapan yang sadar peran, berbasis data terverifikasi, mendukung streaming SSE dengan fallback non-streaming, skor risiko hibrid, simulasi biaya, dan tetap human-in-the-loop tanpa kebocoran PII.

Prinsip yang tidak berubah: **AI tidak pernah menghitung gaji**. Semua angka berasal dari `PayrollCalculator`, `TaxCalculator`, `BpjsCalculator`, dan `OvertimeCalculator`. AI hanya menjelaskan, merangkum, menyarankan, dan menyusun draf.

## 2. Keputusan Terpilih (Dari Pertanyaan Terbuka)
1. **Tipografi & Merek**: Tetap menggunakan tumpukan font sistem (nol permintaan font lintas/eksternal agar Lighthouse optimal) dan identitas produk **Sistem Penggajian** dengan monogram **PG**.
2. **Endpoint AI**: Mengimplementasikan SSE streaming (`HttpResponse.BodyHandlers.ofLines()`) dengan deteksi kemampuan dan fallback otomatis ke mode non-streaming.
3. **Ambang Risiko**: Menggunakan ambang default deterministik (lonjakan bruto > 30%, lembur di atas Q3 + 1.5 x IQR, neto negatif, perubahan jumlah karyawan, duplikasi rekening via hash).

## 3. Pagar Wajib (Dipertahankan)
1. **Determinisme hitung** tetap di `domain/service`. AI tidak dipanggil di dalam alur kalkulasi.
2. **Zero PII ke LLM**: `AiPromptSanitizer` wajib untuk setiap payload (NIK/NPWP, rekening, email, telepon, nama karyawan diganti `EMP-xxxx`).
3. **Tanpa dependency baru yang berat**: HTTP tetap `java.net.http.HttpClient`, JSON tetap Jackson 3 (`tools.jackson.databind`).
4. **Clean Architecture & JaCoCo 100%**: seluruh kode di luar `framework/view` dan `framework/auth` wajib 100% terliput (INSTRUCTION dan BRANCH).
5. **Graceful degradation**: bila `OPENAI_KEY` kosong atau placeholder `key`, atau layanan mati, seluruh fitur payroll berjalan normal.
6. **Otorisasi berlapis**: setiap fitur AI memeriksa `Permission` yang sama dengan halaman sumbernya.

## 4. Pilar A: Redesain Frontend (M13 - M14)
- **Design Tokens**: `--pr-primary: #4F46E5`, `--pr-accent: #06B6D4`, `--pr-bg: #F6F7FB` (terang) / `#0A0F1E` (gelap), `--pr-surface`, `--pr-surface-2`, `--pr-gradient-hero`, elevasi 3 tingkat bernuansa indigo, radius 10/14/20 px, animasi dimatikan pada `prefers-reduced-motion`.
- **Shell (`MainLayout`)**: Sidebar dikelompokkan dengan `VaadinIcon` dan dapat diciutkan (tersimpan di `localStorage`); Topbar dengan Command Palette (`Ctrl/Cmd + K`), chip periode aktif + badge status, tombol Asisten AI, `ThemeToggle`, dan avatar pengguna.
- **Auth (`LoginView`, `RegisterView`)**: Layout dua kolom dengan hero bergradien di kiri dan formulir di kanan; hero menyusut rapi di mobile.
- **Komponen Baru**: `KpiCard` (nilai, delta, `Sparkline`), `RingProgress`, `WaterfallChart`, `Avatar`, `SkeletonBlock`, `CommandPalette`, `PageHeader` yang ditingkatkan.
- **Dashboard & Halaman Inti**: Dashboard berbasis peran (HR, Finance, Employee), tab pada `PayrollRunDetailView`, kop gradien tipis pada `PayslipDialog` (tetap bersih saat `@media print`), linimasa pada `RulesView` dan `AuditLogView`, ilustrasi SVG pada `RouteNotFoundView`.

## 5. Pilar B: AI Payroll Copilot (M15 - M17)
- **Gateway & Keamanan (`adapter/ai`, `domain/service`)**: `IAiGateway` mendukung `complete`, `stream`, dan `health`. `OpenAiCompatibleGateway` mendukung SSE streaming + fallback, retry 1x untuk 429/5xx, dan circuit breaker (5 gagal berturut-turut -> jeda 60 detik). Dilengkapi `AiResponseCache` (TTL 10 menit), `AiRateLimiter` (30 panggilan/jam per user), `AiNumberVerifier`, `RiskScorer`, `ScenarioSimulator`, dan tabel `ai_feedback`.
- **Fitur P0**:
  - `AI-1` Copilot (panel obrolan `AiPanel` dengan `@Push`, planner-executor whitelist, chip "Dasar data", verifikasi angka).
  - `AI-2` Panel Risiko Run (`RiskReviewUseCase` + `RiskScorer` hibrid).
  - `AI-3` Penasihat Kesiapan (`ReadinessAdvisorUseCase`).
  - `AI-4` Tanya Slip Saya & Selisih Slip (`PayslipDiffUseCase`).
- **Fitur P1/P2**:
  - `AI-5` Simulasi Biaya & Proyeksi (`ForecastUseCase` + `ScenarioSimulator`).
  - `AI-6` Impor Pintar (`SmartImportUseCase`).
  - `AI-7` Draf Komunikasi (`DraftMessageUseCase`).
  - `AI-8` Laporan Eksekutif Bulanan (`ExecutiveReportUseCase`).
  - `AI-9` Ringkas Audit & Dampak Aturan (peningkatan).
  - `AI-10` Pusat Status AI (`AiStatusView` di `/ai-status` khusus Admin: health ping, toggle fitur, kill switch, statistik).
  - `AI-12` Umpan Balik (`ai_feedback` jempol naik/turun).

## 6. Rencana Milestone (M13 - M18)
- **M13**: Fondasi Desain (tokens v3, `AppSidebar` berikon & menciut, `CommandPalette`, `LoginView`/`RegisterView` 2 kolom, `KpiCard`, `Sparkline`, `RingProgress`, `Avatar`, `SkeletonBlock`).
- **M14**: Pembaruan Halaman Inti (Dashboard 3 peran, `EmployeesView`, `PayrollRunDetailView` bertab, `PayslipDialog`, `ReportsView`, `RulesView`, `AuditLogView`, `RouteNotFoundView`).
- **M15**: Fondasi AI v2 (`IAiGateway` streaming + circuit breaker, `AiPromptSanitizer`, `AiNumberVerifier`, `RiskScorer`, `ScenarioSimulator`, `AiResponseCache`, `AiRateLimiter`, `ai_feedback`, 100% JaCoCo).
- **M16**: Fitur AI P0 (`CopilotUseCase`, `RiskReviewUseCase`, `ReadinessAdvisorUseCase`, `PayslipDiffUseCase`, `AiPanel` dengan `@Push`).
- **M17**: Fitur AI P1/P2 (`ForecastUseCase`, `SmartImportUseCase`, `DraftMessageUseCase`, `ExecutiveReportUseCase`, `AiAdminUseCase`, `AiStatusView`).
- **M18**: Pengerasan, QA (`qa/run-audits.mjs` Lighthouse + axe + Playwright), dokumentasi (`DECISIONS.md`, `QA.md`, `README.md`), dan commit akhir.
