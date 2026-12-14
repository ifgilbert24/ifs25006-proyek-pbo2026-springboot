package org.delcom.ifs25006springbootpayroll.usecase;

import org.delcom.ifs25006springbootpayroll.domain.PasswordHasher;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.Permission;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.repository.IAuditRepository;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Manajemen akun pengguna, reset kata sandi sementara, dan pembaruan profil pribadi.
 */
public class UserAdminUseCase {

    public record CreatedUser(User user, String temporaryPassword) {
    }

    private final IUserRepository userRepository;
    private final IAuditRepository auditRepository;
    private final Clock clock;

    public UserAdminUseCase(IUserRepository userRepository, IAuditRepository auditRepository, Clock clock) {
        this.userRepository = userRepository;
        this.auditRepository = auditRepository;
        this.clock = clock;
    }

    public List<User> listAll(User actor) {
        UseCaseGuard.require(actor, Permission.MANAGE_USERS);
        return userRepository.findAll();
    }

    public CreatedUser create(User actor, String username, String fullName, Role role) {
        Permission required = role == Role.EMPLOYEE ? Permission.CREATE_EMPLOYEE_ACCOUNT : Permission.MANAGE_USERS;
        UseCaseGuard.require(actor, required);
        String cleanUsername = User.normalizeUsername(username);
        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            throw new ConflictException("Username sudah digunakan.");
        }
        String tempPass = PasswordHasher.generateTemporaryPassword();
        User created = userRepository.save(new User(
                0,
                cleanUsername,
                PasswordHasher.hash(tempPass),
                fullName,
                role,
                null,
                true,
                true,
                0,
                null,
                LocalDateTime.now(clock)
        ));
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.USER_CREATED, "User", String.valueOf(created.getId()),
                "Membuat akun " + created.getUsername() + " dengan peran " + created.getRole().name());
        return new CreatedUser(created, tempPass);
    }

    public User update(User actor, int userId, String fullName, Role role, boolean active) {
        UseCaseGuard.require(actor, Permission.MANAGE_USERS);
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        if (target.getId() == actor.getId() && !active) {
            throw new ValidationException("Anda tidak dapat menonaktifkan akun Anda sendiri.");
        }
        if (target.isActive() && target.getRole() == Role.ADMIN
                && role != Role.ADMIN
                && userRepository.countActiveByRole(Role.ADMIN) <= 1) {
            throw new ValidationException("Minimal harus ada satu Admin aktif.");
        }
        target.updateAdminFields(fullName, role, active);
        User saved = userRepository.save(target);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.USER_UPDATED, "User", String.valueOf(saved.getId()),
                "Memperbarui pengguna " + saved.getUsername() + " (role=" + saved.getRole().name() + ", active=" + saved.isActive() + ")");
        return saved;
    }

    public User deactivate(User actor, int userId) {
        UseCaseGuard.require(actor, Permission.MANAGE_USERS);
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        if (target.getId() == actor.getId()) {
            throw new ValidationException("Anda tidak dapat menonaktifkan akun Anda sendiri.");
        }
        target.deactivate();
        User saved = userRepository.save(target);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.USER_DEACTIVATED, "User", String.valueOf(saved.getId()),
                "Menonaktifkan pengguna " + saved.getUsername());
        return saved;
    }

    public String resetPassword(User actor, int userId) {
        UseCaseGuard.require(actor, Permission.MANAGE_USERS);
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        String tempPass = PasswordHasher.generateTemporaryPassword();
        target.resetPassword(PasswordHasher.hash(tempPass));
        userRepository.save(target);
        UseCaseGuard.audit(auditRepository, clock, actor, AuditAction.USER_PASSWORD_RESET, "User", String.valueOf(target.getId()),
                "Mereset kata sandi pengguna " + target.getUsername());
        return tempPass;
    }

    public User updateProfile(int userId, String fullName, String currentPassword, String newPasswordOrBlank) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        boolean changingPassword = newPasswordOrBlank != null && !newPasswordOrBlank.isEmpty();
        if (changingPassword && !PasswordHasher.matches(currentPassword, user.getPasswordHash())) {
            throw new ValidationException("Kata sandi saat ini tidak sesuai.");
        }
        user.updateProfile(fullName, newPasswordOrBlank);
        User saved = userRepository.save(user);
        if (changingPassword) {
            UseCaseGuard.audit(auditRepository, clock, saved, AuditAction.PASSWORD_CHANGED, "User", String.valueOf(saved.getId()),
                    "Mengubah kata sandi dari halaman profil");
        }
        return saved;
    }

    public User updatePhoto(int userId, String photoPath) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("Pengguna tidak ditemukan."));
        user.updatePhoto(photoPath);
        return userRepository.save(user);
    }
}
