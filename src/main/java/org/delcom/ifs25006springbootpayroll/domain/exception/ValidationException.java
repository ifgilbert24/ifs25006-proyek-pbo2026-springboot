package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Dilempar saat masukan pengguna melanggar validasi domain.
 */
public class ValidationException extends DomainException {

    public ValidationException(String message) {
        super(message);
    }
}
