package org.delcom.ifs25006springbootpayroll;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Memuat pasangan kunci-nilai dari berkas {@code .env} lokal ke properti sistem JVM
 * tanpa menimpa variabel lingkungan OS atau flag JVM yang sudah ada.
 */
public final class DotEnv {

    private DotEnv() {
    }

    public static void load() {
        load(Path.of(".env"));
    }

    public static void load(Path path) {
        load(path, System::getenv);
    }

    static void load(Path path, UnaryOperator<String> envLookup) {
        if (path == null || !Files.exists(path) || !Files.isRegularFile(path)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            for (String rawLine : lines) {
                String line = rawLine.trim();
                if (line.startsWith("\uFEFF")) {
                    line = line.substring(1).trim();
                }
                if (line.startsWith("export ")) {
                    line = line.substring(7).trim();
                }
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eqIndex = line.indexOf('=');
                if (eqIndex <= 0) {
                    continue;
                }
                String key = line.substring(0, eqIndex).trim();
                String value = stripQuotes(line.substring(eqIndex + 1).trim());
                String envVal = envLookup.apply(key);
                if ((envVal == null || envVal.isBlank()) && System.getProperty(key) == null) {
                    System.setProperty(key, value);
                }
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Gagal membaca berkas .env: " + path, ex);
        }
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2) {
            boolean doubleQuoted = value.startsWith("\"") && value.endsWith("\"");
            boolean singleQuoted = value.startsWith("'") && value.endsWith("'");
            if (doubleQuoted || singleQuoted) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }
}
