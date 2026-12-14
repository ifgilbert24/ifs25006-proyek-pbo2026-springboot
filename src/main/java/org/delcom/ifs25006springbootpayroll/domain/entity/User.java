package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.PasswordHasher;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.LocalDateTime;

/**
 * Akun pengguna sistem penggajian beserta status penguncian dan rotasi kata sandi.
 */
public class User {

    private int id;
    private String username;
    private String passwordHash;
    private String fullName;
    private Role role;
    private String photoPath;
    private boolean active;
    private boolean mustChangePassword;
    private int failedAttempts;
    private LocalDateTime lockedUntil;
    private final LocalDateTime createdAt;

    public User(
            int id,
            String username,
            String passwordHash,
            String fullName,
            Role role,
            String photoPath,
            boolean active,
            boolean mustChangePassword,
            int failedAttempts,
            LocalDateTime lockedUntil,
            LocalDateTime createdAt
    ) {
        this.id = id;
        this.username = normalizeUsername(username);
        this.passwordHash = passwordHash;
        this.fullName = normalizeFullName(fullName);
        this.role = role;
        this.photoPath = photoPath;
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.failedAttempts = failedAttempts;
        this.lockedUntil = lockedUntil;
        this.createdAt = createdAt;
    }

    public static String normalizeUsername(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new ValidationException("Username tidak boleh kosong.");
        }
        String cleaned = raw.trim().toLowerCase();
        if (cleaned.length() < 3 || cleaned.length() > 100) {
            throw new ValidationException("Username harus 3 sampai 100 karakter.");
        }
        return cleaned;
    }

    public static String normalizeFullName(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new ValidationException("Nama lengkap tidak boleh kosong.");
        }
        String cleaned = raw.trim();
        if (cleaned.length() > 200) {
            throw new ValidationException("Nama lengkap maksimal 200 karakter.");
        }
        return cleaned;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    public boolean recordFailedAttempt(LocalDateTime now) {
        failedAttempts++;
        if (failedAttempts >= 5) {
            lockedUntil = now.plusMinutes(15);
            return true;
        }
        return false;
    }

    public void resetLoginAttempts() {
        failedAttempts = 0;
        lockedUntil = null;
    }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.mustChangePassword = false;
    }

    public void resetPassword(String tempPasswordHash) {
        this.passwordHash = tempPasswordHash;
        this.mustChangePassword = true;
        resetLoginAttempts();
    }

    public void updateAdminFields(String fullName, Role role, boolean active) {
        this.fullName = normalizeFullName(fullName);
        this.role = role;
        this.active = active;
    }

    public void updateProfile(String fullName, String newPasswordOrBlank) {
        this.fullName = normalizeFullName(fullName);
        if (newPasswordOrBlank != null && !newPasswordOrBlank.isEmpty()) {
            PasswordHasher.validateNewPassword(newPasswordOrBlank);
            changePassword(PasswordHasher.hash(newPasswordOrBlank));
        }
    }

    public void updatePhoto(String photoPath) {
        this.photoPath = photoPath;
    }

    public void deactivate() {
        this.active = false;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public String getPhotoPath() {
        return photoPath;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public int getFailedAttempts() {
        return failedAttempts;
    }

    public LocalDateTime getLockedUntil() {
        return lockedUntil;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
