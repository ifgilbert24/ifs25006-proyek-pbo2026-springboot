package org.delcom.ifs25006springbootpayroll.domain.port;

/**
 * Port enkripsi kolom sensitif (NIK, NPWP, dan nomor rekening bank).
 */
public interface IFieldCipher {

    String encrypt(String plainText);

    String decrypt(String cipherText);
}
