package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Dilempar saat transisi status atau perubahan pada periode terkunci tidak diizinkan.
 */
public class InvalidStateException extends DomainException {

    public InvalidStateException(String message) {
        super(message);
    }
}
