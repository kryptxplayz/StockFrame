package dev.kryptx.stockframe.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CountStyleTest {

    @Test
    void exactWritesPlainDigitsLikePottersExample() {
        assertEquals("0", CountStyle.EXACT.format(0));
        assertEquals("5048", CountStyle.EXACT.format(5048));
        assertEquals("92732", CountStyle.EXACT.format(92_732));
        assertEquals("999999", CountStyle.EXACT.format(999_999));
    }

    @Test
    void groupedAddsThousandsSeparators() {
        assertEquals("64", CountStyle.GROUPED.format(64));
        assertEquals("1,216", CountStyle.GROUPED.format(1_216));
        assertEquals("92,732", CountStyle.GROUPED.format(92_732));
        assertEquals("999,999", CountStyle.GROUPED.format(999_999));
    }

    @Test
    void shortUsesThreeSignificantDigitsAndNeverRoundsUp() {
        assertEquals("999", CountStyle.SHORT.format(999));
        assertEquals("1K", CountStyle.SHORT.format(1_000));
        assertEquals("1.21K", CountStyle.SHORT.format(1_216));
        assertEquals("5.04K", CountStyle.SHORT.format(5_048));
        assertEquals("92.7K", CountStyle.SHORT.format(92_732));
        assertEquals("999K", CountStyle.SHORT.format(999_999)); // not "1000K": a screen must not overstate stock
    }

    @Test
    void shortIsExactWhereDoublesWouldDrift() {
        // With double maths 1.15 * 100 = 114.999..., which floors to "1.14". These must come out exact.
        assertEquals("1.15K", CountStyle.SHORT.format(1_150));
        assertEquals("1.15M", CountStyle.SHORT.format(1_150_000));
        assertEquals("2.3M", CountStyle.EXACT.format(2_300_000));
        assertEquals("8.1B", CountStyle.GROUPED.format(8_100_000_000L));
    }

    @Test
    void everyStyleSwitchesToMillionsAndBillions() {
        for (CountStyle style : CountStyle.values()) {
            assertEquals("1M", style.format(1_000_000));
            assertEquals("1.25M", style.format(1_250_000));
            assertEquals("34.5M", style.format(34_567_890));
            assertEquals("3.4B", style.format(3_400_000_000L));
        }
    }

    @Test
    void trillionsAndQuadrillionsForHugeEnergyStores() {
        assertEquals("1.5T", CountStyle.EXACT.format(1_500_000_000_000L));
        assertEquals("999B", CountStyle.SHORT.format(999_999_999_999L));
        assertEquals("2.25Q", CountStyle.GROUPED.format(2_250_000_000_000_000L));
    }

    @Test
    void creativeAmountsAreInfinite() {
        // Refined Storage's creative controller reports Long.MAX_VALUE; it once rendered as "9223372036B".
        for (CountStyle style : CountStyle.values()) {
            assertEquals("∞", style.format(Long.MAX_VALUE));
            assertEquals("∞", style.format(CountStyle.INFINITE));
        }
        // Just below the threshold is still a (huge) number, not infinity.
        assertEquals("4611Q", CountStyle.EXACT.format(CountStyle.INFINITE - 1));
    }

    @Test
    void parseFallsBackToExactForUnknownNames() {
        assertEquals(CountStyle.SHORT, CountStyle.parse("SHORT"));
        assertEquals(CountStyle.EXACT, CountStyle.parse("nonsense"));
        assertEquals(CountStyle.EXACT, CountStyle.parse(""));
    }

    @Test
    void nextCyclesThroughAllStyles() {
        assertEquals(CountStyle.GROUPED, CountStyle.EXACT.next());
        assertEquals(CountStyle.SHORT, CountStyle.GROUPED.next());
        assertEquals(CountStyle.EXACT, CountStyle.SHORT.next());
    }
}
