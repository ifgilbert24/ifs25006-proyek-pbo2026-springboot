package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.PasswordHasher;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Layanan autentikasi, penguncian akun setelah gagal berulang, penggantian sandi, dan inisialisasi admin awal.
 */
public class AuthUseCase {

    private static final String BAD_CREDENTIALS = "Username atau kata sandi salah.";
    private static final String ACCOUNT_LOCKED = "Terlalu banyak percobaan. Coba lagi dalam 15 menit.";

    private final IUserRepository userRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public AuthUseCase(IUserRepository userRepository, IAuditRepository auditRepository, Clock clock) {
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException(BAD_CREDENTIALS);
        }
        Optional<User> found = userRepository.findByUsername(username);
        if (found.isEmpty() || !found.get().isActive()) {
            throw new ValidationException(BAD_CREDENTIALS);
        }
        User user = found.get();
        LocalDateTime now = LocalDateTime.now(clock);
        if (user.isLocked(now)) {
            throw new ValidationException(ACCOUNT_LOCKED);
        }
        if (!PasswordHasher.matches(password, user.getPasswordHash())) {
            boolean lockedNow = user.recordFailedAttempt(now);
            userRepository.save(user);
            auditRepository.append(new AuditLog(
                    0, user.getId(), user.getFullName(),
                    lockedNow ? AuditAction.LOGIN_LOCKED : AuditAction.LOGIN_FAILED,
                    "User", String.valueOf(user.getId()),
                    lockedNow ? "Akun dikunci 15 menit setelah 5 gagal login" : "Percobaan login gagal ke-" + user.getFailedAttempts(),
                    now
            ));
            throw new ValidationException(lockedNow ? ACCOUNT_LOCKED : BAD_CREDENTIALS);
        }
        user.resetLoginAttempts();
        return userRepository.save(user);
    }

    public User changePassword(int userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        if (!PasswordHasher.matches(currentPassword, user.getPasswordHash())) {
            throw new ValidationException("Kata sandi saat ini tidak sesuai.");
        }
        PasswordHasher.validateNewPassword(newPassword);
        user.changePassword(PasswordHasher.hash(newPassword));
        User saved = userRepository.save(user);
        UseCaseGuard.audit(auditRepository, clock, saved, AuditAction.PASSWORD_CHANGED, "User", String.valueOf(saved.getId()), "Mengubah kata sandi pribadi");
        return saved;
    }

    public User ensureRootAdmin(String rootUsername, String rootPassword) {
        String normalized = User.normalizeUsername(rootUsername);
        Optional<User> existing = userRepository.findByUsername(normalized);
        if (existing.isPresent()) {
            return existing.get();
        }
        User root = new User(
                0,
                normalized,
                PasswordHasher.hash(rootPassword),
                "Administrator Sistem",
                Role.ADMIN,
                null,
                true,
                false,
                0,
                null,
                LocalDateTime.now(clock)
        );
        return userRepository.save(root);
    }

    /** Mendaftarkan akun mandiri dengan peran terendah EMPLOYEE. */
    public User registerEmployee(String username, String fullName, String password) {
        String normalizedUsername = User.normalizeUsername(username);
        if (userRepository.findByUsername(normalizedUsername).isPresent()) {
            throw new ConflictException("Username sudah digunakan.");
        }
        PasswordHasher.validateNewPassword(password);
        LocalDateTime now = LocalDateTime.now(clock);
        User saved = userRepository.save(new User(
                0,
                normalizedUsername,
                PasswordHasher.hash(password),
                fullName,
                Role.EMPLOYEE,
                null,
                true,
                false,
                0,
                null,
                now
        ));
        UseCaseGuard.audit(
                auditRepository,
                clock,
                saved,
                AuditAction.USER_CREATED,
                "User",
                String.valueOf(saved.getId()),
                "Registrasi mandiri akun karyawan"
        );
        return saved;
    }
}
