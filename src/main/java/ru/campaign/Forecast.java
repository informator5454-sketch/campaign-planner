package ru.campaign;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Forecast(long clicks, long leads, BigDecimal spend, BigDecimal costPerLead) {
    public static Forecast calculate(String budget, String cpc, String conversion) {
        BigDecimal limit = number(budget);
        BigDecimal price = number(cpc);
        BigDecimal rate = number(conversion);
        if (limit.signum() == 0 || price.signum() == 0 || rate.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Invalid range");
        }
        long clicks = limit.divideToIntegralValue(price).longValueExact();
        long leads = rate.multiply(BigDecimal.valueOf(clicks)).movePointLeft(2).longValue();
        BigDecimal spend = price.multiply(BigDecimal.valueOf(clicks)).setScale(2);
        BigDecimal cpl = leads == 0 ? null
                : spend.divide(BigDecimal.valueOf(leads), 2, RoundingMode.HALF_UP);
        return new Forecast(clicks, leads, spend, cpl);
    }

    private static BigDecimal number(String raw) {
        if (raw == null || !raw.matches("[0-9]{1,9}([.,][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Invalid decimal");
        }
        return new BigDecimal(raw.replace(',', '.'));
    }

    String json() {
        return "{\"clicks\":" + clicks + ",\"leads\":" + leads
                + ",\"spend\":" + spend + ",\"costPerLead\":" + costPerLead + "}";
    }
}
