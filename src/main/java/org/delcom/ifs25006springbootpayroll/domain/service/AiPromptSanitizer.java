package org.delcom.ifs25006springbootpayroll.domain.service;

import java.util.regex.Pattern;

/**
 * Pembersih teks prompt agar NIK, NPWP, dan nomor rekening tidak terkirim ke layanan AI eksternal.
 */
public final class AiPromptSanitizer {

    private static final Pattern NIK_OR_NPWP = Pattern.compile("\\b\\d{15,16}\\b");
    private static final Pattern BANK_ACCOUNT_HINT = Pattern.compile(
            "(?i)(rekening|no\\.?\\s*rek|rek\\.?)\\s*:?\\s*\\d[\\d\\s-]{6,22}\\d"
    );

    private AiPromptSanitizer() {
    }

    public static String sanitize(String input) {
        if (input == null) {
            return "";
        }
        String step1 = NIK_OR_NPWP.matcher(input).replaceAll("[ID-DISAMARKAN]");
        return BANK_ACCOUNT_HINT.matcher(step1).replaceAll("$1 [REKENING-DISAMARKAN]");
    }
}
