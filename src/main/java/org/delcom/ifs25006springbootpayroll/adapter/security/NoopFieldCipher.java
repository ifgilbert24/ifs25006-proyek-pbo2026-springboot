package org.delcom.ifs25006springbootpayroll.adapter.security;

import org.delcom.ifs25006springbootpayroll.domain.port.IFieldCipher;

/**
 * Cipher tanpa enkripsi untuk lingkungan pengembangan ketika DATA_ENC_KEY tidak disetel.
 */
public class NoopFieldCipher implements IFieldCipher {

    @Override
    public String encrypt(String plainText) {
        return plainText;
    }

    @Override
    public String decrypt(String cipherText) {
        return cipherText;
    }
}
