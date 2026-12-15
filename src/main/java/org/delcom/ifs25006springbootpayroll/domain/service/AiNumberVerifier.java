package org.delcom.ifs25006springbootpayroll.domain.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifikator angka deterministik yang memeriksa apakah angka nominal dalam jawaban AI berasal dari konteks data.
 */
public final class AiNumberVerifier {

    public record VerificationResult(boolean verified, List<String> unverifiedNumbers) {
    }

    private static final Pattern NUMBER_TOKEN = Pattern.compile(
            "\\b\\d{1,3}(?:[.,]\\d{3}){1,6}(?:,\\d{1,4})?\\b|\\b\\d{4,18}\\b"
    );

    private AiNumberVerifier() {
    }

    public static VerificationResult verify(String aiText, String contextText) {
        if (aiText == null || aiText.isBlank()) {
            return new VerificationResult(true, List.of());
        }
        Set<String> allowed = extractNormalized(contextText);
        List<String> unmatched = new ArrayList<>();
        Matcher matcher = NUMBER_TOKEN.matcher(aiText);
        while (matcher.find()) {
            String raw = matcher.group();
            String norm = normalize(raw);
            if (!isIgnoredYear(norm) && !allowed.contains(norm) && !unmatched.contains(raw)) {
                unmatched.add(raw);
            }
        }
        return new VerificationResult(unmatched.isEmpty(), List.copyOf(unmatched));
    }

    private static Set<String> extractNormalized(String text) {
        Set<String> set = new HashSet<>();
        if (text == null || text.isBlank()) {
            return set;
        }
        Matcher matcher = NUMBER_TOKEN.matcher(text);
        while (matcher.find()) {
            set.add(normalize(matcher.group()));
        }
        return set;
    }

    private static String normalize(String token) {
        return token.replace(".", "").replace(",", "");
    }

    private static boolean isIgnoredYear(String digits) {
        if (digits.length() != 4) {
            return false;
        }
        int num = Integer.parseInt(digits);
        return num >= 1900 && num <= 2099;
    }
}
