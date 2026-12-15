package org.delcom.ifs25006springbootpayroll;

import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.component.page.Inline;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class DotEnvTest {

    @Test
    void loadsValidEntriesAndSkipsInvalidLines(@TempDir Path tempDir) throws IOException {
        String existingKey = "DOTENV_PREEXISTING_PROP";
        System.setProperty(existingKey, "original");
        String existingEnvKey = System.getenv().keySet().stream().findFirst().orElse("PATH");

        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, "\uFEFFDOTENV_BOM=bomval\n" + """
                # baris komentar

                MALFORMED_LINE
                =EMPTY_KEY
                =
                DOTENV_PLAIN=hello
                export DOTENV_EXPORT=exported
                DOTENV_DOUBLE="world"
                DOTENV_SINGLE='value'
                DOTENV_MISMATCH="abc'
                DOTENV_SINGLE_MISMATCH='abc"
                DOTENV_SINGLE_CHAR=a
                DOTENV_BLANK_OS_ENV=fromDotEnv
                DOTENV_PREEXISTING_PROP=overrideAttempt
                """ + existingEnvKey + "=shouldNotOverrideEnv\n");

        try {
            DotEnv.load(envFile);
            DotEnv.load(envFile, key -> "DOTENV_BLANK_OS_ENV".equals(key) ? "   " : System.getenv(key));
            assertEquals("bomval", System.getProperty("DOTENV_BOM"));
            assertEquals("hello", System.getProperty("DOTENV_PLAIN"));
            assertEquals("exported", System.getProperty("DOTENV_EXPORT"));
            assertEquals("world", System.getProperty("DOTENV_DOUBLE"));
            assertEquals("value", System.getProperty("DOTENV_SINGLE"));
            assertEquals("\"abc'", System.getProperty("DOTENV_MISMATCH"));
            assertEquals("'abc\"", System.getProperty("DOTENV_SINGLE_MISMATCH"));
            assertEquals("a", System.getProperty("DOTENV_SINGLE_CHAR"));
            assertEquals("fromDotEnv", System.getProperty("DOTENV_BLANK_OS_ENV"));
            assertEquals("original", System.getProperty(existingKey));
            assertNull(System.getProperty(existingEnvKey));
        } finally {
            System.clearProperty(existingKey);
            System.clearProperty("DOTENV_BOM");
            System.clearProperty("DOTENV_PLAIN");
            System.clearProperty("DOTENV_EXPORT");
            System.clearProperty("DOTENV_DOUBLE");
            System.clearProperty("DOTENV_SINGLE");
            System.clearProperty("DOTENV_MISMATCH");
            System.clearProperty("DOTENV_SINGLE_MISMATCH");
            System.clearProperty("DOTENV_SINGLE_CHAR");
            System.clearProperty("DOTENV_BLANK_OS_ENV");
        }
    }

    @Test
    void ignoresNullMissingAndDirectoryPaths(@TempDir Path tempDir) throws IOException {
        assertDoesNotThrow(() -> DotEnv.load(null));
        assertDoesNotThrow(() -> DotEnv.load(tempDir.resolve("missing.env")));
        assertDoesNotThrow(() -> DotEnv.load(tempDir));
        assertDoesNotThrow(() -> DotEnv.load());
        assertDoesNotThrow(() -> DotEnv.loadFirstExisting(null, tempDir.resolve("missing.env"), tempDir));

        Path fallbackEnv = tempDir.resolve("fallback.env");
        Files.writeString(fallbackEnv, "DOTENV_FALLBACK=ok\n");
        try {
            DotEnv.loadFirstExisting(tempDir.resolve("missing.env"), fallbackEnv);
            assertEquals("ok", System.getProperty("DOTENV_FALLBACK"));
        } finally {
            System.clearProperty("DOTENV_FALLBACK");
        }
    }

    @Test
    void throwsUncheckedIoOnUnreadableInvalidUtf8File(@TempDir Path tempDir) throws IOException {
        Path badFile = tempDir.resolve("bad.env");
        Files.write(badFile, new byte[]{(byte) 0xFF, (byte) 0xFE, (byte) 0xFD});
        assertThrows(UncheckedIOException.class, () -> DotEnv.load(badFile));
    }

    @Test
    void coversAppShellConfigurationAndMain() {
        AppShellSettings settings = mock(AppShellSettings.class);
        new App().configurePage(settings);
        verify(settings).setPageTitle("Sistem Penggajian | Payroll");
        verify(settings).addMetaTag(anyString(), anyString());
        verify(settings).addInlineWithContents(any(Inline.Position.class), anyString(), any(Inline.Wrapping.class));

        App.main(new String[]{
                "--spring.main.web-application-type=none",
                "--spring.profiles.active=test",
                "--spring.main.register-shutdown-hook=false",
                "--spring.autoconfigure.exclude="
                        + "com.vaadin.flow.spring.SpringBootAutoConfiguration,"
                        + "com.vaadin.flow.spring.SpringSecurityAutoConfiguration,"
                        + "com.vaadin.flow.spring.VaadinApplicationConfiguration,"
                        + "com.vaadin.flow.spring.VaadinScopesConfig,"
                        + "com.vaadin.flow.spring.VaadinServletConfiguration"
        });
    }
}
