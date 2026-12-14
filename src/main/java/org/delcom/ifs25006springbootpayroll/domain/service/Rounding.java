package org.delcom.ifs25006springbootpayroll.domain.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pusat aturan pembulatan nilai Rupiah dan dasar PKP tahunan.
 */
public final class Rounding {

    private Rounding() {
    }

    public static long rupiah(BigDecimal value, RoundingMode mode) {
        return value.setScale(0, mode).longValueExact();
    }

    public static long floorToThousand(long pkp) {
        if (pkp <= 0L) {
            return 0L;
        }
        return (pkp / 1000L) * 1000L;
    }
}
