package org.delcom.ifs25006springbootpayroll.domain.port;

/**
 * Gerbang abstrak untuk layanan AI generatif yang bersifat opsional dan dapat diganti pada pengujian.
 */
public interface IAiGateway {

    boolean isEnabled();

    String complete(String systemPrompt, String userPrompt);
}
