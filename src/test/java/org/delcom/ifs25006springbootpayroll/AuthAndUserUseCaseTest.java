package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryAuditRepository;
import org.delcom.ifs25006springbootpayroll.adapter.repository.InMemoryUserRepository;
import org.delcom.ifs25006springbootpayroll.domain.PasswordHasher;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditAction;
import org.delcom.ifs25006springbootpayroll.domain.entity.AuditLog;
import org.delcom.ifs25006springbootpayroll.domain.entity.Role;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.exception.ConflictException;
import org.delcom.ifs25006springbootpayroll.domain.exception.EntityNotFoundException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ForbiddenException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AuditFilter;
import org.delcom.ifs25006springbootpayroll.usecase.AuthUseCase;
import org.delcom.ifs25006springbootpayroll.usecase.UserAdminUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthAndUserUseCaseTest {

    private static final Instant BASE = Instant.parse("2026-12-01T02:00:00Z");

    private InMemoryUserRepository userRepo;
    private InMemoryAuditRepository auditRepo;
    private Clock clock;
    private AuthUseCase auth;
    private UserAdminUseCase userAdmin;
    private User admin;

    @BeforeEach
    void setUp() {
        userRepo = new InMemoryUserRepository();
        auditRepo = new InMemoryAuditRepository();
        clock = Clock.fixed(BASE, ZoneId.of("Asia/Jakarta"));
        auth = new AuthUseCase(userRepo, auditRepo, clock);
        userAdmin = new UserAdminUseCase(userRepo, auditRepo, clock);
        admin = auth.ensureRootAdmin("admin", "AdminPass123");
    }

    @Test
    void ensureRootAdminIsIdempotent() {
        User second = auth.ensureRootAdmin("admin", "OtherPass999");
        assertEquals(admin.getId(), second.getId());
        assertEquals(Role.ADMIN, second.getRole());
    }

    @Test
    void registerEmployeeSucceedsAndRejectsDuplicate() {
        User registered = auth.registerEmployee("sari.emp", "Sari Karyawan", "SariPass123");
        assertEquals(Role.EMPLOYEE, registered.getRole());
        assertFalse(registered.isMustChangePassword());
        assertTrue(registered.isActive());

        assertThrows(ConflictException.class,
                () -> auth.registerEmployee("sari.emp", "Sari Duplikat", "SariPass123"));
        assertThrows(ValidationException.class,
                () -> auth.registerEmployee("budi.emp", "Budi", "lemah"));
    }

    @Test
    void loginLockoutAndChangePasswordFlow() {
        UserAdminUseCase.CreatedUser created = userAdmin.create(admin, "rina.hr", "Rina HR", Role.HR);
        assertTrue(created.user().isMustChangePassword());

        assertThrows(ValidationException.class, () -> auth.login(null, "abc"));
        assertThrows(ValidationException.class, () -> auth.login("rina.hr", null));
        assertThrows(ValidationException.class, () -> auth.login("", "abc"));
        assertThrows(ValidationException.class, () -> auth.login("rina.hr", ""));
        assertThrows(ValidationException.class, () -> auth.login("unknown", "Pass1234"));

        for (int i = 1; i <= 4; i++) {
            ValidationException ex = assertThrows(ValidationException.class, () -> auth.login("rina.hr", "Wrong1234"));
            assertEquals("Username atau kata sandi salah.", ex.getMessage());
        }
        ValidationException lockedEx = assertThrows(ValidationException.class, () -> auth.login("rina.hr", "Wrong1234"));
        assertEquals("Terlalu banyak percobaan. Coba lagi dalam 15 menit.", lockedEx.getMessage());

        assertThrows(ValidationException.class, () -> auth.login("rina.hr", created.temporaryPassword()));

        AuthUseCase afterUnlock = new AuthUseCase(userRepo, auditRepo,
                Clock.fixed(BASE.plusSeconds(16 * 60L), ZoneId.of("Asia/Jakarta")));
        User loggedIn = afterUnlock.login("rina.hr", created.temporaryPassword());
        assertEquals(0, loggedIn.getFailedAttempts());

        assertThrows(EntityNotFoundException.class, () -> afterUnlock.changePassword(999, "a", "NewPass123"));
        assertThrows(ValidationException.class, () -> afterUnlock.changePassword(loggedIn.getId(), "WrongPass1", "NewPass123"));
        User changed = afterUnlock.changePassword(loggedIn.getId(), created.temporaryPassword(), "StrongPass1");
        assertFalse(changed.isMustChangePassword());
        assertTrue(PasswordHasher.matches("StrongPass1", changed.getPasswordHash()));

        List<AuditAction> actions = auditRepo.search(new AuditFilter(null, null, null, null), 0, 50)
                .stream().map(AuditLog::action).toList();
        assertTrue(actions.contains(AuditAction.LOGIN_FAILED));
        assertTrue(actions.contains(AuditAction.LOGIN_LOCKED));
        assertTrue(actions.contains(AuditAction.PASSWORD_CHANGED));
    }

    @Test
    void userAdminPermissionsAndLastAdminGuards() {
        UserAdminUseCase.CreatedUser hr = userAdmin.create(admin, "hr.satu", "HR Satu", Role.HR);
        User hrUser = hr.user();

        assertEquals(2, userAdmin.listAll(admin).size());
        assertThrows(ForbiddenException.class, () -> userAdmin.listAll(hrUser));
        assertThrows(ForbiddenException.class, () -> userAdmin.create(hrUser, "fin.satu", "Fin", Role.FINANCE));
        UserAdminUseCase.CreatedUser empUser = userAdmin.create(hrUser, "sari.emp", "Sari", Role.EMPLOYEE);
        assertEquals(Role.EMPLOYEE, empUser.user().getRole());

        assertThrows(ConflictException.class, () -> userAdmin.create(admin, "hr.satu", "Dup", Role.HR));

        assertThrows(ValidationException.class, () -> userAdmin.update(admin, admin.getId(), "Admin", Role.ADMIN, false));
        assertThrows(ValidationException.class, () -> userAdmin.update(admin, admin.getId(), "Admin", Role.HR, true));
        assertThrows(ValidationException.class, () -> userAdmin.deactivate(admin, admin.getId()));
        assertThrows(EntityNotFoundException.class, () -> userAdmin.update(admin, 999, "X", Role.HR, true));
        assertThrows(EntityNotFoundException.class, () -> userAdmin.deactivate(admin, 999));
        assertThrows(EntityNotFoundException.class, () -> userAdmin.resetPassword(admin, 999));

        User updatedHr = userAdmin.update(admin, hrUser.getId(), "HR Baru", Role.FINANCE, true);
        assertEquals(Role.FINANCE, updatedHr.getRole());

        String resetTemp = userAdmin.resetPassword(admin, hrUser.getId());
        assertNotEquals(hr.temporaryPassword(), resetTemp);

        UserAdminUseCase.CreatedUser secondAdmin = userAdmin.create(admin, "admin2", "Admin 2", Role.ADMIN);
        User deactivatedAdmin2 = userAdmin.deactivate(admin, secondAdmin.user().getId());
        assertFalse(deactivatedAdmin2.isActive());
        assertThrows(ForbiddenException.class, () -> userAdmin.listAll(null));
        assertThrows(ForbiddenException.class, () -> userAdmin.listAll(deactivatedAdmin2));
        assertThrows(ValidationException.class, () -> auth.login("admin2", secondAdmin.temporaryPassword()));
        // Update inactive admin and demote active admin when 2 active admins exist
        userAdmin.update(admin, deactivatedAdmin2.getId(), "Admin2 Nonaktif", Role.ADMIN, false);
        UserAdminUseCase.CreatedUser extraAdmin = userAdmin.create(admin, "admin3", "Admin 3", Role.ADMIN);
        userAdmin.update(admin, extraAdmin.user().getId(), "Admin3 Demoted", Role.HR, true);
        admin = userAdmin.update(admin, admin.getId(), "Administrator Sistem", Role.ADMIN, true);

        assertThrows(ValidationException.class, () -> userAdmin.deactivate(admin, admin.getId()));

        UserAdminUseCase.CreatedUser fin = userAdmin.create(admin, "budi.fin", "Budi", Role.FINANCE);
        userAdmin.deactivate(admin, fin.user().getId());

        assertThrows(EntityNotFoundException.class, () -> userAdmin.updateProfile(999, "X", null, null));
        User profileNullPass = userAdmin.updateProfile(hrUser.getId(), "HR Rename", null, null);
        assertEquals("HR Rename", profileNullPass.getFullName());
        User profileNameOnly = userAdmin.updateProfile(hrUser.getId(), "HR Rename", null, "");
        assertEquals("HR Rename", profileNameOnly.getFullName());
        assertThrows(ValidationException.class, () -> userAdmin.updateProfile(hrUser.getId(), "HR Rename", "Wrong1", "StrongPass2"));
        User profileWithPass = userAdmin.updateProfile(hrUser.getId(), "HR Final", resetTemp, "StrongPass2");
        assertFalse(profileWithPass.isMustChangePassword());

        assertThrows(EntityNotFoundException.class, () -> userAdmin.updatePhoto(999, "/uploads/a.png"));
        User withPhoto = userAdmin.updatePhoto(hrUser.getId(), "/uploads/a.png");
        assertEquals("/uploads/a.png", withPhoto.getPhotoPath());
    }
}
