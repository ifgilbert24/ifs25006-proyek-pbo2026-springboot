package org.delcom.ifs25006springbootpayroll.domain.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Pembersih teks prompt agar NIK, NPWP, rekening, email, telepon, dan nama karyawan tidak terkirim ke LLM eksternal.
 */
public final class AiPromptSanitizer {

    private static final Pattern NIK_OR_NPWP = Pattern.compile("\\b\\d{15,16}\\b");
    private static final Pattern BANK_ACCOUNT_HINT = Pattern.compile(
            "(?i)(rekening|no\\.?\\s?rek|rek\\.?)\\s?:?\\s?\\d[\\d\\s-]{6,22}\\d"
    );
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]{1,63}(?:\\.[A-Za-z0-9-]{1,63}){1,8}"
    );
    private static final Pattern PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(?:\\+62|62|0)8\\d{7,12}(?!\\d)"
    );

    private AiPromptSanitizer() {
    }

    public static String sanitize(String input) {
        if (input == null) {
            return "";
        }
        String clean = NIK_OR_NPWP.matcher(input).replaceAll("[ID-DISAMARKAN]");
        clean = BANK_ACCOUNT_HINT.matcher(clean).replaceAll("$1 [REKENING-DISAMARKAN]");
        clean = EMAIL_PATTERN.matcher(clean).replaceAll("[EMAIL-DISAMARKAN]");
        return PHONE_PATTERN.matcher(clean).replaceAll("[TELP-DISAMARKAN]");
    }

    public static String sanitize(String input, Map<String, String> nameToEmployeeNo) {
        String clean = sanitize(input);
        if (nameToEmployeeNo == null || nameToEmployeeNo.isEmpty() || clean.isEmpty()) {
            return clean;
        }
        List<Map.Entry<String, String>> entries = new ArrayList<>(nameToEmployeeNo.entrySet());
        entries.sort(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed());
        for (Map.Entry<String, String> entry : entries) {
            String name = entry.getKey().trim();
            if (name.length() >= 3) {
                String code = entry.getValue().isBlank() ? "[NAMA-DISAMARKAN]" : entry.getValue();
                clean = Pattern.compile(Pattern.quote(name), Pattern.CASE_INSENSITIVE).matcher(clean).replaceAll(code);
            }
        }
        return clean;
    }
}
