import { chromium } from 'playwright';
import AxeBuilder from '@axe-core/playwright';
import lighthouse from 'lighthouse';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const REPORTS_DIR = path.join(__dirname, 'reports');
fs.mkdirSync(REPORTS_DIR, { recursive: true });

const BASE_URL = (process.env.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
const ROOT_USERNAME = process.env.ROOT_USERNAME || 'admin';
const ROOT_PASSWORD = process.env.ROOT_PASSWORD || 'admin';

function findBrowserExecutable() {
    const candidates = [
        'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
        'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
        'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
        'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe'
    ];
    for (const p of candidates) {
        if (fs.existsSync(p)) return p;
    }
    return undefined;
}

const BROWSER_EXE = findBrowserExecutable();
const DEBUG_PORT = 9333;

async function waitForVaadin(page) {
    await page.waitForLoadState('networkidle');
    await page.waitForTimeout(400);
}

async function fillVaadinField(locator, value) {
    await locator.waitFor({ state: 'visible', timeout: 8000 });
    await locator.fill(value);
    await locator.press('Tab');
}

async function login(page, username, password) {
    await page.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle' });
    await fillVaadinField(page.locator('#login-username input'), username);
    await fillVaadinField(page.locator('#login-password input'), password);
    await page.locator('#login-submit').click();
    await page.waitForURL(url => !url.pathname.endsWith('/login'), { timeout: 15000 });
    await waitForVaadin(page);
}

async function clickDialogButton(dialog, namePattern) {
    const btn = dialog.getByRole('button', { name: namePattern });
    await btn.waitFor({ state: 'visible', timeout: 8000 });
    await btn.click({ force: true });
}

async function logout(page) {
    await page.locator('#nav-logout').click();
    await page.waitForURL(url => url.pathname.endsWith('/login'), { timeout: 10000 });
    await waitForVaadin(page);
}

async function checkViewportAndAxe(page, routePath, label, viewports, axeResults) {
    for (const vp of viewports) {
        await page.setViewportSize({ width: vp.width, height: vp.height });
        await page.goto(`${BASE_URL}${routePath}`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);

        const overflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth);
        if (overflow) {
            throw new Error(`Horizontal overflow detected at ${routePath} (${vp.width}px)`);
        }
        await page.screenshot({ path: path.join(REPORTS_DIR, `${label}-${vp.width}.png`), fullPage: true });
    }

    await page.setViewportSize({ width: 1280, height: 800 });
    await page.goto(`${BASE_URL}${routePath}`, { waitUntil: 'networkidle' });
    await waitForVaadin(page);

    for (const theme of ['light', 'dark']) {
        await page.evaluate(t => {
            if (t === 'dark') {
                document.documentElement.setAttribute('data-theme', 'dark');
            } else {
                document.documentElement.removeAttribute('data-theme');
            }
        }, theme);
        await page.waitForTimeout(150);

        const axe = await new AxeBuilder({ page })
            .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa', 'best-practice'])
            .analyze();
        axeResults.push({
            route: `${routePath} (${theme})`,
            violations: axe.violations.map(v => ({
                id: v.id,
                impact: v.impact,
                description: v.description,
                nodes: v.nodes.length
            }))
        });
    }
    await page.evaluate(() => document.documentElement.removeAttribute('data-theme'));
}

async function runLighthouseAudit(url, formFactor, cookieHeader, slug) {
    const flags = {
        port: DEBUG_PORT,
        output: ['json', 'html'],
        onlyCategories: ['performance', 'accessibility', 'best-practices', 'seo'],
        formFactor,
        screenEmulation: formFactor === 'desktop'
            ? { mobile: false, width: 1350, height: 940, deviceScaleFactor: 1, disabled: false }
            : { mobile: true, width: 412, height: 823, deviceScaleFactor: 1.75, disabled: false },
        throttling: formFactor === 'desktop'
            ? { rttMs: 40, throughputKbps: 10240, cpuSlowdownMultiplier: 1, requestLatencyMs: 0, downloadThroughputKbps: 0, uploadThroughputKbps: 0 }
            : undefined,
        throttlingMethod: 'simulate',
        extraHeaders: cookieHeader ? { Cookie: cookieHeader } : undefined
    };
    const runnerResult = await lighthouse(url, flags);
    const cats = runnerResult.lhr.categories;
    const summary = {
        url,
        formFactor,
        performance: Math.round((cats.performance?.score ?? 0) * 100),
        accessibility: Math.round((cats.accessibility?.score ?? 0) * 100),
        bestPractices: Math.round((cats['best-practices']?.score ?? 0) * 100),
        seo: Math.round((cats.seo?.score ?? 0) * 100)
    };
    fs.writeFileSync(path.join(REPORTS_DIR, `lh-${slug}-${formFactor}.json`), runnerResult.report[0]);
    fs.writeFileSync(path.join(REPORTS_DIR, `lh-${slug}-${formFactor}.html`), runnerResult.report[1]);
    return summary;
}

async function main() {
    if (!BROWSER_EXE) {
        throw new Error('Chrome atau Edge tidak ditemukan di sistem.');
    }

    const browser = await chromium.launch({
        executablePath: BROWSER_EXE,
        headless: true,
        args: [`--remote-debugging-port=${DEBUG_PORT}`, '--no-sandbox']
    });

    const consoleErrors = [];
    const axeResults = [];
    const lhResults = [];
    const viewports = [
        { width: 360, height: 800 },
        { width: 768, height: 1024 },
        { width: 1280, height: 800 }
    ];

    try {
        const context = await browser.newContext({ viewport: { width: 1280, height: 800 } });
        const page = await context.newPage();
        page.on('console', msg => {
            if (msg.type() === 'error') consoleErrors.push(msg.text());
        });
        page.on('pageerror', err => consoleErrors.push(String(err)));

        // 1. Audit /login & /register anonim (light + dark)
        await checkViewportAndAxe(page, '/login', 'login', viewports, axeResults);
        await checkViewportAndAxe(page, '/register', 'register', viewports, axeResults);
        lhResults.push(await runLighthouseAudit(`${BASE_URL}/login`, 'mobile', null, 'login'));
        lhResults.push(await runLighthouseAudit(`${BASE_URL}/login`, 'desktop', null, 'login'));

        // 2. Uji gagal login & login Admin
        await page.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle' });
        await fillVaadinField(page.locator('#login-username input'), ROOT_USERNAME);
        await fillVaadinField(page.locator('#login-password input'), 'SalahPassword1');
        await page.locator('#login-submit').click();
        await page.getByRole('alert').waitFor({ state: 'visible', timeout: 5000 });

        await login(page, ROOT_USERNAME, ROOT_PASSWORD);

        // Uji Pusat Status AI, Profil, Pengguna, Command Palette, dan Copilot Drawer sebagai Admin
        await checkViewportAndAxe(page, '/ai-status', 'ai-status', viewports, axeResults);
        await checkViewportAndAxe(page, '/profile', 'profile', viewports, axeResults);
        await checkViewportAndAxe(page, '/users', 'users', viewports, axeResults);
        await page.goto(`${BASE_URL}/ai-status`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        await Promise.all([
            page.waitForResponse(r => r.url().includes('v-r=uidl'), { timeout: 25000 }),
            page.locator('#ai-ping-btn').click()
        ]);
        await waitForVaadin(page);

        await page.locator('#cmd-palette-btn').click();
        const cmdDlg = page.locator('vaadin-dialog[opened][aria-label="Pencarian Cepat (Ctrl+K)"]');
        await cmdDlg.locator('#cmd-palette-input input').waitFor({ state: 'visible', timeout: 5000 });
        await clickDialogButton(cmdDlg, 'Tutup');

        await page.locator('#ai-copilot-toggle').click();
        await page.locator('#ai-copilot-drawer').waitFor({ state: 'visible', timeout: 5000 });
        await page.getByRole('button', { name: 'Tutup panel Copilot', exact: true }).click();
        await page.locator('#ai-copilot-drawer').waitFor({ state: 'hidden', timeout: 5000 });

        // Buat user HR dan Finance untuk E2E penuh
        const suffix = Date.now().toString().slice(-6);
        const hrUser = `hr.qa.${suffix}`;
        const finUser = `fin.qa.${suffix}`;
        const empUser = `emp.qa.${suffix}`;

        const createRoleUser = async (username, fullName, roleLabel) => {
            await page.goto(`${BASE_URL}/users`, { waitUntil: 'networkidle' });
            await waitForVaadin(page);
            await page.locator('#user-add').click();
            const dialog = page.locator('vaadin-dialog[opened][aria-label="Tambah Pengguna"]');
            await fillVaadinField(dialog.getByLabel('Username'), username);
            await fillVaadinField(dialog.getByLabel('Nama Lengkap'), fullName);
            const combo = dialog.locator('vaadin-combo-box input');
            if (roleLabel !== 'HR') {
                await combo.focus();
                await combo.fill(roleLabel);
                await page.waitForTimeout(300);
                await combo.press('ArrowDown');
                await combo.press('Enter');
                await combo.press('Tab');
            }
            await clickDialogButton(dialog, 'Buat Akun');
            const tempDialog = page.locator('vaadin-dialog[opened][aria-label="Kata Sandi Sementara"]');
            const tempInput = tempDialog.locator('vaadin-text-field input');
            await tempInput.waitFor({ state: 'visible', timeout: 8000 });
            const tempPass = await tempInput.inputValue();
            await clickDialogButton(tempDialog, 'Tutup');
            await tempInput.waitFor({ state: 'hidden', timeout: 5000 });
            return tempPass;
        };

        const hrTemp = await createRoleUser(hrUser, 'Rina QA', 'HR');
        const finTemp = await createRoleUser(finUser, 'Budi QA', 'Finance');

        await logout(page);

        // 3. Finance ganti sandi awal dulu
        await login(page, finUser, finTemp);
        await fillVaadinField(page.locator('#password-current input'), finTemp);
        await fillVaadinField(page.locator('#password-new input'), 'FinQa2026!');
        await page.locator('#password-save').click();
        await waitForVaadin(page);
        await logout(page);

        // 4. HR login, paksa ganti sandi, setup Departemen, Karyawan, Absensi, Run Payroll
        await login(page, hrUser, hrTemp);
        await fillVaadinField(page.locator('#password-current input'), hrTemp);
        await fillVaadinField(page.locator('#password-new input'), 'HrQa2026!');
        await page.locator('#password-save').click();
        await waitForVaadin(page);

        // Buat Departemen
        await page.goto(`${BASE_URL}/departments`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        await page.locator('#dept-add').click();
        const deptDlg = page.locator('vaadin-dialog[opened]');
        await fillVaadinField(deptDlg.locator('vaadin-text-field input'), `Produk QA ${suffix}`);
        await clickDialogButton(deptDlg, 'Simpan');
        await waitForVaadin(page);

        // Buat Karyawan + akun
        await page.goto(`${BASE_URL}/employees/new`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        await fillVaadinField(page.getByLabel('Nama Lengkap'), 'Sari QA');
        await fillVaadinField(page.getByLabel('Nama Pemilik Rekening'), 'Sari QA');
        await fillVaadinField(page.getByLabel('NIK (16 digit)'), `3171234567${suffix}`);
        await fillVaadinField(page.getByLabel('Nomor Rekening'), `12345${suffix}`);
        await page.getByRole('tab', { name: 'Kepegawaian' }).click();
        await fillVaadinField(page.getByLabel('Jabatan'), 'Analis QA');
        await page.getByRole('tab', { name: 'Akun' }).click();
        await page.getByRole('checkbox', { name: 'Buat akun login Karyawan otomatis' }).click();
        await fillVaadinField(page.getByLabel('Username Akun Karyawan'), empUser);
        await page.locator('#employee-save').click();

        const empDlg = page.locator('vaadin-dialog[opened][aria-label="Akun Karyawan Dibuat"]');
        const empTempInput = empDlg.locator('vaadin-text-field input');
        await empTempInput.waitFor({ state: 'visible', timeout: 8000 });
        const empTemp = await empTempInput.inputValue();
        await clickDialogButton(empDlg, /Lanjut/i);
        await waitForVaadin(page);

        // Isi hadir penuh absensi bulan berjalan
        await page.goto(`${BASE_URL}/attendance`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        await page.getByRole('button', { name: 'Isi hadir penuh untuk yang belum diisi' }).click();
        await clickDialogButton(page.locator('vaadin-dialog[opened]'), 'Isi Hadir Penuh');
        await waitForVaadin(page);

        // Buat & hitung Run Payroll
        await page.goto(`${BASE_URL}/payroll`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        const existingDetail = page.getByRole('button', { name: 'Buka Detail' }).first();
        if (await existingDetail.count() === 0) {
            await page.locator('#run-create').click();
            await clickDialogButton(page.locator('vaadin-dialog[opened]'), 'Buat Run');
            await waitForVaadin(page);
        } else {
            await existingDetail.click();
            await waitForVaadin(page);
        }
        const calcBtn = page.locator('#run-calculate');
        if (await calcBtn.isVisible()) {
            await calcBtn.click();
            await page.locator('#readiness-panel').waitFor({ state: 'visible', timeout: 10000 });
            await page.waitForTimeout(1000);
        }

        const hrCookies = await context.cookies();
        const hrCookieHeader = hrCookies.map(c => `${c.name}=${c.value}`).join('; ');

        await checkViewportAndAxe(page, '/', 'dashboard-hr', viewports, axeResults);
        await checkViewportAndAxe(page, '/employees', 'employees', viewports, axeResults);
        await checkViewportAndAxe(page, '/payroll', 'payroll', viewports, axeResults);

        for (const [slug, r] of [['dashboard', '/'], ['employees', '/employees'], ['payroll', '/payroll']]) {
            lhResults.push(await runLighthouseAudit(`${BASE_URL}${r}`, 'mobile', hrCookieHeader, slug));
            lhResults.push(await runLighthouseAudit(`${BASE_URL}${r}`, 'desktop', hrCookieHeader, slug));
        }

        // Finance approve & pay agar karyawan punya slip untuk diaudit
        await logout(page);
        await login(page, finUser, 'FinQa2026!');
        await page.goto(`${BASE_URL}/payroll`, { waitUntil: 'networkidle' });
        await waitForVaadin(page);
        await page.getByRole('button', { name: 'Buka Detail' }).first().click();
        await waitForVaadin(page);

        if (await page.locator('#run-approve').isVisible()) {
            await page.locator('#run-approve').click();
            await clickDialogButton(page.locator('vaadin-dialog[opened]'), 'Setujui payroll');
            await waitForVaadin(page);
        }
        if (await page.locator('#run-pay').isVisible()) {
            await page.locator('#run-pay').click();
            const payDlg = page.locator('vaadin-dialog[opened]');
            await payDlg.getByRole('checkbox').check();
            await waitForVaadin(page);
            await payDlg.getByRole('button', { name: 'Konfirmasi Dibayar' }).click();
            await payDlg.waitFor({ state: 'hidden', timeout: 8000 });
            await waitForVaadin(page);
        }
        await logout(page);

        // Employee login, ganti password sementara, audit /my-payslips
        await login(page, empUser, empTemp);
        await fillVaadinField(page.locator('#password-current input'), empTemp);
        await fillVaadinField(page.locator('#password-new input'), 'EmpQa2026!');
        await page.locator('#password-save').click();
        await waitForVaadin(page);

        const empCookies = await context.cookies();
        const empCookieHeader = empCookies.map(c => `${c.name}=${c.value}`).join('; ');
        await checkViewportAndAxe(page, '/my-payslips', 'my-payslips', viewports, axeResults);
        lhResults.push(await runLighthouseAudit(`${BASE_URL}/my-payslips`, 'mobile', empCookieHeader, 'my-payslips'));
        lhResults.push(await runLighthouseAudit(`${BASE_URL}/my-payslips`, 'desktop', empCookieHeader, 'my-payslips'));

        const summaryReport = { consoleErrors, axeResults, lhResults };
        fs.writeFileSync(path.join(REPORTS_DIR, 'qa-summary.json'), JSON.stringify(summaryReport, null, 2));

        console.log('=== AXE SUMMARY ===');
        for (const a of axeResults) {
            console.log(`${a.route}: ${a.violations.length} violations`);
            for (const v of a.violations) {
                console.log(`  - [${v.impact}] ${v.id} (${v.nodes} nodes): ${v.description}`);
            }
        }
        console.log('=== LIGHTHOUSE SUMMARY ===');
        for (const l of lhResults) {
            console.log(`${l.formFactor.padEnd(7)} ${l.url} -> Perf=${l.performance} A11y=${l.accessibility} BP=${l.bestPractices} SEO=${l.seo}`);
        }
        console.log(`Console errors: ${consoleErrors.length}`);

        const totalAxe = axeResults.reduce((acc, r) => acc + r.violations.length, 0);
        const lhFailed = lhResults.some(l => {
            const minPerf = l.formFactor === 'desktop' ? 95 : 77;
            return l.performance < minPerf || l.accessibility < 100 || l.bestPractices < 100 || l.seo < 100;
        });
        if (totalAxe > 0 || consoleErrors.length > 0 || lhFailed) {
            process.exitCode = 1;
        }
    } finally {
        await browser.close();
    }
}

main().catch(err => {
    console.error(err);
    process.exit(1);
});
