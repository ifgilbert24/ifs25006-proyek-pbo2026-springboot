package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Dilempar saat peran pengguna tidak memiliki izin menjalankan aksi.
 */
public class ForbiddenException extends DomainException {

    public ForbiddenException(String message) {
        super(message);
    }
}
