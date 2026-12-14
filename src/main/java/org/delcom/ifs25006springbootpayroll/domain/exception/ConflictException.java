package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Dilempar saat terjadi konflik versi optimistic locking atau duplikasi data unik.
 */
public class ConflictException extends DomainException {

    public ConflictException(String message) {
        super(message);
    }
}
