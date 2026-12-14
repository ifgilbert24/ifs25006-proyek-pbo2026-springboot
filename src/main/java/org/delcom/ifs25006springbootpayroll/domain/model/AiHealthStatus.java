package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Status kesehatan koneksi layanan AI, dukungan streaming, dan latensi ping terakhir.
 */
public record AiHealthStatus(
        boolean enabled,
        boolean reachable,
        boolean streamingSupported,
        String model,
        long latencyMs,
        String message
) {
}
