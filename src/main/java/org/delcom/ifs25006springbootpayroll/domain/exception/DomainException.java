package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Pengecualian dasar untuk seluruh kesalahan aturan domain penggajian.
 */
public abstract class DomainException extends RuntimeException {

    protected DomainException(String message) {
        super(message);
    }

    protected DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
