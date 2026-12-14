package org.delcom.ifs25006springbootpayroll.domain.exception;

/**
 * Dilempar saat entitas yang diminta tidak ditemukan atau tidak boleh diakses pemiliknya.
 */
public class EntityNotFoundException extends DomainException {

    public EntityNotFoundException(String message) {
        super(message);
    }
}
