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
