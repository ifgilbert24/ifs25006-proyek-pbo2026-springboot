package org.delcom.ifs25006springbootpayroll.domain.model;

import java.math.BigDecimal;

/**
 * Satu lapisan tarif progresif Pasal 17 UU PPh (batas atas null untuk lapisan teratas).
 */
public record TaxBracket(
        Long upperBound,
        BigDecimal rate
) {
}
