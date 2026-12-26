package ru.campaign;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ForecastTest {
    @Test void typicalCampaign() {
        assertEquals(new Forecast(1000, 50, new BigDecimal("50000.00"), new BigDecimal("1000.00")),
                Forecast.calculate("50000", "50", "5"));
    }

    @Test void onlyWholeClicksAndLeadsCount() {
        assertEquals(new Forecast(3, 1, new BigDecimal("90.00"), new BigDecimal("90.00")),
                Forecast.calculate("100", "30", "50"));
    }

    @Test void insufficientBudget() {
        assertEquals(new Forecast(0, 0, new BigDecimal("0.00"), null),
                Forecast.calculate("10", "15", "100"));
    }

    @Test void zeroConversion() {
        assertNull(Forecast.calculate("500", "5", "0").costPerLead());
    }

    @Test void decimalCommaAndFullConversion() {
        assertEquals(3L, Forecast.calculate("0,30", "0.10", "100").leads());
    }

    @Test void costIsRoundedHalfUp() {
        assertEquals(new BigDecimal("1.67"), Forecast.calculate("5", "1", "60").costPerLead());
    }

    @Test void rejectFreeClicks() {
        assertThrows(IllegalArgumentException.class, () -> Forecast.calculate("100", "0", "10"));
    }

    @Test void rejectImpossibleRate() {
        assertThrows(IllegalArgumentException.class, () -> Forecast.calculate("100", "1", "100.01"));
    }

    @Test void rejectInvalidBudget() {
        for (String value : new String[]{null, "", "-1", "0", "NaN", "1e9", "2.345", "1000000000"}) {
            assertThrows(IllegalArgumentException.class, () -> Forecast.calculate(value, "1", "5"));
        }
    }
}
