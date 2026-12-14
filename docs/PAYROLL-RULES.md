# Aturan Perhitungan Payroll dan Referensi Regulasi

Dokumen ini mencatat seluruh rumus, tarif, batas, sumber hukum, dan contoh perhitungan manual yang menjadi acuan golden test pada `PayrollCalculatorGoldenTest`.
Tanggal verifikasi sumber: 14 Desember 2026.

## 1. Sumber Regulasi Terverifikasi

| Topik | Dasar Hukum | Nilai Berlaku | Sumber Resmi (Diakses 14 Des 2026) |
|---|---|---|---|
| PPh 21 metode TER | PP Nomor 58 Tahun 2023 & PMK Nomor 168 Tahun 2023 | Kategori A (TK/0, TK/1, K/0: 44 lapisan 0% s.d. 34%), Kategori B (TK/2, TK/3, K/1, K/2: 40 lapisan 0% s.d. 34%), Kategori C (K/3: 41 lapisan 0% s.d. 34%). Berlaku mulai 1 Jan 2024 | https://peraturan.bpk.go.id/Details/273688/pp-no-58-tahun-2023, https://www.pajak.go.id |
| Tarif Progresif Pasal 17 | UU Nomor 7 Tahun 2021 (UU HPP) | 0 s.d. 60 jt: 5%; >60 jt s.d. 250 jt: 15%; >250 jt s.d. 500 jt: 25%; >500 jt s.d. 5 M: 30%; >5 M: 35% | https://www.pajak.go.id |
| PTKP Tahunan | PMK Nomor 101/PMK.010/2016 | TK/0: 54.000.000; TK/1: 58.500.000; TK/2: 63.000.000; TK/3: 67.500.000; K/0: 58.500.000; K/1: 63.000.000; K/2: 67.500.000; K/3: 72.000.000 | https://jdih.kemenkeu.go.id |
| Biaya Jabatan | PMK Nomor 168 Tahun 2023 | 5% dari penghasilan bruto, maksimal Rp 500.000/bulan (Rp 6.000.000/tahun) | https://jdih.kemenkeu.go.id |
| Tanpa NPWP | UU PPh Pasal 21 ayat (5a) | +20% (pengali 1,20) saat `hasNpwp = false`; dapat diubah ke 0% lewat versi aturan bila NIK tervalidasi penuh sebagai NPWP | https://www.pajak.go.id |
| BPJS Kesehatan | Perpres Nomor 82 Tahun 2018 jo. Perpres Nomor 64 Tahun 2020 | Perusahaan 4%, Karyawan 1%, batas atas upah Rp 12.000.000/bulan | https://peraturan.bpk.go.id, https://www.bpjs-kesehatan.go.id |
| BPJS Ketenagakerjaan | PP 44/2015, PP 45/2015, PP 46/2015 | JHT: 3,7% perusahaan, 2% karyawan. JP: 2% perusahaan, 1% karyawan, batas upah Rp 10.547.400 (efektif 1 Mar 2025) dan Rp 11.086.300 (efektif 1 Mar 2026). JKK: 0,24%/0,54%/0,89%/1,27%/1,74% (kelas 1-5). JKM: 0,30% perusahaan | https://www.bpjsketenagakerjaan.go.id |
| Lembur | PP Nomor 35 Tahun 2021 & Kepmenakertrans 102/2004 | Upah sejam = `monthlyWage / 173`. Hari kerja: jam ke-1 `1,5x`, jam berikutnya `2,0x` (peringatan batas PP 35/2021: 4 jam/hari, 18 jam/minggu). Hari istirahat (5 hari kerja): jam 1-8 `2,0x`, jam ke-9 `3,0x`, jam 10-11 `4,0x` | https://peraturan.bpk.go.id, https://kemnaker.go.id |
| THR | Permenaker Nomor 6 Tahun 2016 | Masa kerja >= 12 bulan: 1 x `monthlyWage`; 1-11 bulan: `(bulanMasaKerja / 12) x monthlyWage` | https://kemnaker.go.id |
| Upah Minimum | Konfigurasi perusahaan (acuan UMP DKI Jakarta) | Rp 5.396.761 (hanya memicu peringatan WARNING bila gaji pokok di bawah nilai ini) | https://kemnaker.go.id |

## 2. Rumus Inti Mesin Hitung

1. **Prorata**: Bila karyawan masuk di tengah bulan periode atau berhenti di tengah bulan periode, hari kerja kalender aktif dalam bulan tersebut dibagi jumlah hari kalender bulan tersebut (`activeCalendarDays / daysInMonth`). Selain itu `1`.
2. **Upah Bulanan Penuh (`monthlyWage`)**: `basicSalary + sum(FIXED_MONTHLY allowances)`.
3. **Upah Dasar BPJS (`wage`)**: `BASIC (rounded) + sum(ALLOWANCE_FIXED rounded)`.
4. **Pendapatan**:
   - `BASIC = round(basicSalary * prorata)`
   - `ALLOWANCE_FIXED = round(amount * prorata)` per tunjangan tetap
   - `ALLOWANCE_DAILY = round(amount * presentDays)` per tunjangan harian
   - `OVERTIME = round((monthlyWage / 173) * (effectiveWeekdayHours + effectiveRestdayHours))`
   - `ADJ_EARNING = amount` per penyesuaian pendapatan
5. **Potongan & Kontribusi Perusahaan**:
   - `ABSENCE = round((monthlyWage / workingDays) * absentDays)` (bila `absentDays > 0`)
   - `BPJS_KES_EMP = round(min(wage, capKes) * 0.01)` | `BPJS_KES_ER = round(min(wage, capKes) * 0.04)`
   - `BPJS_JHT_EMP = round(wage * 0.02)` | `BPJS_JHT_ER = round(wage * 0.037)`
   - `BPJS_JP_EMP = round(min(wage, capJp) * 0.01)` | `BPJS_JP_ER = round(min(wage, capJp) * 0.02)`
   - `BPJS_JKK_ER = round(wage * jkkRate)` | `BPJS_JKM_ER = round(wage * 0.003)` (bila `bpjsJht || bpjsJp`)
   - `ADJ_DEDUCTION = amount` per penyesuaian potongan
6. **Penghasilan Bruto Pajak (`taxableGross`)**:
   `sum(taxable EARNING lines) - ABSENCE + BPJS_KES_ER + BPJS_JKK_ER + BPJS_JKM_ER`.
7. **PPh 21**:
   - Bulan biasa (`TER`): bila `taxableGross <= 0`, `PPH21 = 0`. Selain itu `PPH21 = round(taxableGross * terRate)`. Bila `!hasNpwp`, kalikan `round(PPH21_base * 1.20)` (atau dari `PPH21 = round(taxableGross * terRate * (1 + surcharge))`, menggunakan satu pembulatan rupiah akhir sesuai rumus `round(taxableGross * terRate)` lalu dikali surcharge atau sesuai spesifikasi PRD: jika `hasNpwp = false`, kalikan hasil dengan `(1 + surcharge)`).
   - Masa pajak terakhir (`ANNUAL`):
     `grossSetahun = prevTaxableGross + openingGross + taxableGross`
     `biayaJabatan = min(round(grossSetahun * 0.05), 500_000L * monthsWorkedInYear)`
     `iuranPensiun = prevEmpJhtJp + openingEmpJhtJp + BPJS_JHT_EMP + BPJS_JP_EMP`
     `neto = max(grossSetahun - biayaJabatan - iuranPensiun, 0)`
     `pkp = floor1000(max(neto - ptkpTahunan, 0))`
     `pajakSetahun = progressiveTax(pkp)` (dikali `(1 + surcharge)` bila `!hasNpwp`, dibulatkan rupiah)
     `PPH21 = pajakSetahun - (prevPph21Paid + openingPph21Paid)` (dijepit ke 0 bila `!allowNegativePph`).
8. **Total**:
   - `grossIncome = sum(EARNING)`
   - `totalDeductions = sum(DEDUCTION)`
   - `netPay = grossIncome - totalDeductions - PPH21`
   - `employerCost = grossIncome + sum(EMPLOYER_CONTRIBUTION)`

## 3. Contoh Hitung Manual (Basis Golden Test)

Semua contoh memakai aturan berlaku tahun 2026 (batas JP Rp 11.086.300 untuk Maret 2026 ke atas, batas Kesehatan Rp 12.000.000, NPWP aktif kecuali Skenario 5, pembulatan `HALF_UP`, tanpa absensi alpha/lembur kecuali disebut).

### Skenario 1: TK/0, Gaji Kecil di Bawah Ambang TER (PPh 0)
- Input: Gaji pokok Rp 4.500.000, TK/0 (TER A), NPWP, JKK kelas 1 (0,24%), Periode Nov 2026 (21 hari kerja, hadir 21).
- `wage = 4.500.000`
- BPJS Karyawan: Kes `45.000`, JHT `90.000`, JP `45.000` (Total Deductions = `180.000`).
- BPJS Perusahaan: Kes `180.000`, JHT `166.500`, JP `90.000`, JKK `10.800`, JKM `13.500` (Total ER = `460.800`).
- `taxableGross = 4.500.000 + 180.000 + 10.800 + 13.500 = 4.704.300` (<= Rp 5.400.000 -> TER A `0%`).
- `PPH21 = 0`, `netPay = 4.500.000 - 180.000 = 4.320.000`, `employerCost = 4.960.800`.

### Skenario 2: K/1 dengan Tunjangan Tetap dan Per-Hari-Hadir
- Input: Gaji pokok Rp 8.000.000, Tunjangan Jabatan (FIXED_MONTHLY, taxable) Rp 1.000.000, Uang Makan (PER_PRESENT_DAY, taxable) Rp 50.000 x 20 hadir = Rp 1.000.000. K/1 (TER B), NPWP, JKK kelas 1, Nov 2026.
- `wage = 8.000.000 + 1.000.000 = 9.000.000`.
- `grossIncome = 10.000.000`.
- BPJS Emp: Kes `90.000`, JHT `180.000`, JP `90.000` (Total = `360.000`).
- BPJS ER: Kes `360.000`, JHT `333.000`, JP `180.000`, JKK `21.600`, JKM `27.000`.
- `taxableGross = 10.000.000 + 360.000 + 21.600 + 27.000 = 10.408.600` (TER B 9.200.001-10.750.000 -> `1,50%`).
- `PPH21 = round(10.408.600 * 0.015) = 156.129`.
- `netPay = 10.000.000 - 360.000 - 156.129 = 9.483.871`.

### Skenario 3: Perbandingan Kategori TER A, B, dan C
- Gaji pokok Rp 10.000.000, NPWP, JKK 1, Nov 2026:
  - Kes ER `400.000`, JKK `24.000`, JKM `30.000` -> `taxableGross = 10.454.000`.
  - Kategori A (TK/0): rentang 10.350.001-10.700.000 -> `2,50%` -> `PPH21 = 261.350`.
  - Kategori B (K/1): rentang 9.200.001-10.750.000 -> `1,50%` -> `PPH21 = 156.810`.
  - Kategori C (K/3): rentang 9.800.001-10.950.000 -> `1,50%` -> `PPH21 = 156.810`.

### Skenario 4: Upah di Atas Batas BPJS Kesehatan dan Batas JP
- Input: Gaji pokok Rp 15.000.000, TK/0 (TER A), NPWP, JKK 1, Nov 2026 (batas Kes Rp 12.000.000, batas JP Rp 11.086.300).
- BPJS Emp: Kes `120.000` (1% x 12 jt), JHT `300.000` (2% x 15 jt), JP `110.863` (1% x 11.086.300) -> Total `530.863`.
- BPJS ER: Kes `480.000`, JHT `555.000`, JP `221.726`, JKK `36.000`, JKM `45.000`.
- `taxableGross = 15.000.000 + 480.000 + 36.000 + 45.000 = 15.561.000` (TER A 15.100.001-16.950.000 -> `7,00%`).
- `PPH21 = round(15.561.000 * 0.07) = 1.089.270`.
- `netPay = 15.000.000 - 530.863 - 1.089.270 = 13.379.867`.

### Skenario 5: Tanpa NPWP (Surcharge +20%)
- Sama seperti Skenario 3 Kategori A (`taxableGross = 10.454.000`, tarif `2,50%`), tetapi `hasNpwp = false`:
- Pajak dasar TER = `261.350`. Dengan surcharge 20%: `round(261.350 * 1.20) = 313.620`.

### Skenario 6: Lembur Hari Kerja, Hari Istirahat, dan Gabungan
- Input: Gaji pokok Rp 8.650.000 (agar `8.650.000 / 173 = 50.000`/jam tepat), TK/0, NPWP, JKK 1, Nov 2026.
  - Lembur hari kerja 3 jam: `1*1,5 + 2*2,0 = 5,5` jam efektif -> `275.000`.
  - Lembur hari istirahat 10 jam: `8*2,0 + 1*3,0 + 1*4,0 = 23,0` jam efektif -> `1.150.000`.
  - Gabungan (3 jam kerja + 10 jam istirahat): `28,5` jam efektif -> `1.425.000`.

### Skenario 7: Alpha Beberapa Hari
- Input: Gaji pokok Rp 6.300.000, 21 hari kerja, hadir 19, alpha 2 hari. TK/0, NPWP, JKK 1, Nov 2026.
- `ABSENCE = round((6.300.000 / 21) * 2) = 600.000`.
- BPJS Emp: Kes `63.000`, JHT `126.000`, JP `63.000` -> `totalDeductions = 600.000 + 252.000 = 852.000`.
- BPJS ER: Kes `252.000`, JKK `15.120`, JKM `18.900`.
- `taxableGross = 6.300.000 - 600.000 + 252.000 + 15.120 + 18.900 = 5.986.020` (TER A 5.950.001-6.300.000 -> `0,75%`).
- `PPH21 = round(5.986.020 * 0.0075) = 44.895`.
- `netPay = 6.300.000 - 852.000 - 44.895 = 5.403.105`.

### Skenario 8: Karyawan Masuk Tengah Bulan (Prorata) dan Berhenti Tengah Bulan (ANNUAL)
- **Masuk 16 Nov 2026** (30 hari kalender, aktif 16..30 = 15 hari -> `prorata = 15/30 = 0,5`), gaji pokok Rp 10.000.000, TK/0, NPWP, JKK 1:
  - `BASIC = 5.000.000` (`wage = 5.000.000`).
  - BPJS Emp: Kes `50.000`, JHT `100.000`, JP `50.000` (Total `200.000`).
  - BPJS ER: Kes `200.000`, JHT `185.000`, JP `100.000`, JKK `12.000`, JKM `15.000`.
  - `taxableGross = 5.000.000 + 200.000 + 12.000 + 15.000 = 5.227.000` -> TER A `0%` -> `PPH21 = 0`, `netPay = 4.800.000`.
- **Berhenti 15 Nov 2026** (aktif 1..15 = 15 hari -> `prorata = 0,5`), masuk sejak Jan 2026 (11 bulan bekerja), `isLastTaxPeriod = true`, TK/0 (PTKP 54.000.000), gaji pokok Rp 10.000.000, NPWP, JKK 1, YTD sebelumnya (Jan-Okt, 10 bulan): bruto pajak `104.540.000`, JHT+JP emp `3.000.000`, PPh21 dipotong `2.613.500`:
  - Bulan Nov: `BASIC = 5.000.000`, `taxableGross = 5.227.000`, JHT+JP emp Nov = `150.000`.
  - `grossSetahun = 104.540.000 + 5.227.000 = 109.767.000`.
  - `biayaJabatan = min(round(109.767.000 * 0.05), 500.000 * 11) = min(5.488.350, 5.500.000) = 5.488.350`.
  - `iuranPensiun = 3.000.000 + 150.000 = 3.150.000`.
  - `neto = 109.767.000 - 5.488.350 - 3.150.000 = 101.128.650`.
  - `pkp = floor1000(101.128.650 - 54.000.000) = 47.128.000`.
  - `pajakSetahun = round(47.128.000 * 0.05) = 2.356.400`.
  - `PPH21 Nov = 2.356.400 - 2.613.500 = -257.100` (pengembalian lebih potong).

### Skenario 9: Tepat di Batas Rentang TER dan Batas Jenjang Progresif (Rp 60 jt & Rp 250 jt)
- TER A batas tepat `5.400.000` (0%) vs `5.400.001` (0,25%) dan batas atas `5.650.000` (0,25%):
  - `calculateProgressive(60_000_000) = 3.000.000`.
  - `calculateProgressive(250_000_000) = 3.000.000 + 28.500.000 = 31.500.000`.

### Skenario 10: Desember dengan THR / Bonus Besar
- Input: Gaji pokok Rp 10.000.000, TK/0, NPWP, JKK 1, Des 2026 (`isLastTaxPeriod = true`), Adjustment EARNING "Bonus Tahunan" Rp 20.000.000 (taxable), YTD Jan-Nov (11 bulan): `prevGross = 114.994.000`, `prevJhtJp = 3.300.000`, `prevPph = 2.874.850`:
  - Bulan Des: `grossIncome = 30.000.000`, BPJS Emp `400.000` (`100k + 200k + 100k`), `taxableGross Des = 30.454.000`.
  - `grossSetahun = 114.994.000 + 30.454.000 = 145.448.000`.
  - `biayaJabatan = 6.000.000` (cap 12 bulan), `iuranPensiun = 3.600.000`.
  - `neto = 135.848.000`, `pkp = 81.848.000`.
  - `pajakSetahun = 60.000.000 * 5% + 21.848.000 * 15% = 3.000.000 + 3.277.200 = 6.277.200`.
  - `PPH21 Des = 6.277.200 - 2.874.850 = 3.402.350`.

### Skenario 11: Saldo Awal Migrasi Tengah Tahun (Juli)
- Karyawan masuk migrasi sistem mulai Juli 2026 (`monthsWorked = 12` pada Desember, `OpeningBalance` Jan-Jun = 6 bulan: bruto `62.724.000`, JHT+JP `1.800.000`, PPh `1.568.100`), plus Jul-Nov di sistem (5 bulan: bruto `52.270.000`, JHT+JP `1.500.000`, PPh `1.306.750`). Total sebelum Des identik dengan Skenario 13.

### Skenario 12: Desember dengan Hasil Negatif (Pengembalian)
- Gaji pokok Rp 6.000.000, TK/0, NPWP, JKK 1, `monthsWorked = 12`.
- Jan-Nov (11 bulan): `taxableGross/bln = 6.000.000 + 240.000 + 14.400 + 18.000 = 6.272.400` -> TER A `0,75%` -> PPh/bln `47.043` -> 11 bln = `517.473`; JHT+JP/bln = `180.000` -> 11 bln = `1.980.000`.
- Des (`isLastTaxPeriod = true`): `grossSetahun = 12 * 6.272.400 = 75.268.800`.
- `biayaJabatan = round(75.268.800 * 0.05) = 3.763.440`, `iuranPensiun = 2.160.000`.
- `neto = 69.345.360`, `pkp = floor1000(69.345.360 - 54.000.000) = 15.345.000`.
- `pajakSetahun = round(15.345.000 * 0.05) = 767.250`... atau jika Jan-Nov sempat mendapat bonus sehingga `prevPph = 1.200.000`, maka `PPH21 Des = 767.250 - 1.200.000 = -432.750` (pengembalian), `netPay = 6.000.000 - 240.000 - (-432.750) = 6.192.750`.

### Skenario 13: Rekonsiliasi 12 Bulan Penuh (Jan-Des)
- Gaji tetap Rp 10.000.000 Jan-Des, TK/0, NPWP, JKK 1, tanpa tunjangan/lembur/bonus:
  - Setiap bulan `taxableGross = 10.454.000`, `JHT+JP = 300.000`.
  - Jan-Nov (11 bulan): `PPH21/bln = 261.350`, total Jan-Nov = `2.874.850`.
  - Des (`grossSetahun = 125.448.000`, `biayaJabatan = 6.000.000`, `iuranPensiun = 3.600.000`, `neto = 115.848.000`, `pkp = 61.848.000`):
    `pajakSetahun = 60.000.000 * 5% + 1.848.000 * 15% = 3.000.000 + 277.200 = 3.277.200`.
  - `PPH21 Des = 3.277.200 - 2.874.850 = 402.350`.
  - Total PPh 21 Jan-Des = `2.874.850 + 402.350 = 3.277.200 == pajakSetahun`.
