package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.security.FieldCipher;
import org.delcom.ifs25006springbootpayroll.adapter.security.NoopFieldCipher;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.adapter.storage.FileStorage;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.port.IFieldCipher;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class AppTest {

    @Autowired
    private IUserRepository userRepository;

    @Autowired
    private AuthUseCase authUseCase;

    @Autowired
    private AppConfig.AppSettings appSettings;

    @Autowired
    private IFieldCipher fieldCipher;

    @Autowired
    private TokenSigner tokenSigner;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Test
    void springContextStartsSeedsAdminAndSupportsLogin() {
        assertNotNull(appSettings);
        assertNotNull(fieldCipher);
        assertNotNull(tokenSigner);

        Optional<User> root = userRepository.findByUsername("admin");
        assertTrue(root.isPresent());
        assertEquals(Role.ADMIN, root.get().getRole());

        User loggedIn = authUseCase.login("admin", "AdminPayroll2026");
        assertEquals("admin", loggedIn.getUsername());
    }

    @Test
    void appConfigEncryptionCookieSecretAndResourceBranches(@TempDir Path tempDir) {
        AppConfig cfg = new AppConfig();

        ResourceHandlerRegistry reg = new ResourceHandlerRegistry(webApplicationContext, webApplicationContext.getServletContext());
        cfg.uploadsResourceConfigurer(new FileStorage(tempDir.toString())).addResourceHandlers(reg);
        cfg.uploadsResourceConfigurer(new FileStorage(tempDir.resolve("belum-ada").toString())).addResourceHandlers(reg);

        assertInstanceOf(NoopFieldCipher.class, cfg.fieldCipher("", false));
        assertInstanceOf(NoopFieldCipher.class, cfg.fieldCipher(null, false));
        assertThrows(IllegalStateException.class, () -> cfg.fieldCipher("", true));
        assertThrows(IllegalStateException.class, () -> cfg.fieldCipher(null, true));

        String validKey = Base64.getEncoder().encodeToString("01234567890123456789012345678901".getBytes(StandardCharsets.UTF_8));
        assertInstanceOf(FieldCipher.class, cfg.fieldCipher(validKey, true));

        TokenSigner randomSigner = cfg.tokenSigner("");
        TokenSigner nullSigner = cfg.tokenSigner(null);
        TokenSigner configuredSigner = cfg.tokenSigner("0123456789abcdef0123456789abcdef");

        Instant exp = Instant.now().plusSeconds(60);
        assertEquals(7, randomSigner.verify(randomSigner.sign(7, exp), Instant.now()).orElseThrow());
        assertEquals(8, nullSigner.verify(nullSigner.sign(8, exp), Instant.now()).orElseThrow());
        assertEquals(9, configuredSigner.verify(configuredSigner.sign(9, exp), Instant.now()).orElseThrow());
    }
}
