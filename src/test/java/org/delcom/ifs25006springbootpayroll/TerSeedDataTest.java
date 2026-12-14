package org.delcom.ifs25006springbootpayroll;

import org.delcom.ifs25006springbootpayroll.adapter.repository.TerSeedData;
import org.delcom.ifs25006springbootpayroll.domain.model.TerRate;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TerSeedDataTest {

    @Test
    void everyCategoryStartsAtZeroIsContiguousEndsOpenAndNonDecreasing() {
        List<TerRate> all = TerSeedData.allRates();
        Map<String, List<TerRate>> byCat = all.stream().collect(Collectors.groupingBy(TerRate::category));
        assertEquals(3, byCat.size());
        assertEquals(44, byCat.get("A").size());
        assertEquals(40, byCat.get("B").size());
        assertEquals(41, byCat.get("C").size());

        for (String cat : List.of("A", "B", "C")) {
            List<TerRate> list = byCat.get(cat);
            assertEquals(0L, list.getFirst().lowerBound(), "Kategori " + cat + " harus mulai dari 0");
            BigDecimal prevRate = BigDecimal.ZERO;
            for (int i = 0; i < list.size(); i++) {
                TerRate current = list.get(i);
                assertTrue(current.rate().compareTo(prevRate) >= 0, "Tarif tidak boleh turun pada " + cat);
                prevRate = current.rate();
                if (i < list.size() - 1) {
                    assertNotNull(current.upperBound());
                    assertEquals(current.upperBound() + 1, list.get(i + 1).lowerBound(),
                            "Celah/tumpang tindih pada " + cat + " indeks " + i);
                } else {
                    assertNull(current.upperBound(), "Baris terakhir harus terbuka pada " + cat);
                }
            }
        }

        TerRate firstA = byCat.get("A").getFirst();
        assertFalse(firstA.matches(-1L));
        assertTrue(firstA.matches(5_400_000L));
        assertFalse(firstA.matches(5_400_001L));
        assertTrue(byCat.get("A").getLast().matches(2_000_000_000L));
    }
}
