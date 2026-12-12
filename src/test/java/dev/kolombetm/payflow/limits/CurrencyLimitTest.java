package dev.kolombetm.payflow.limits;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.assertj.core.api.Assertions.*;
public class CurrencyLimitTest {
    private static final Currency CHF = Currency.getInstance("CHF");

    @Test
    void changeUpdatesBothLimits() {
        CurrencyLimit limit = new CurrencyLimit(CHF, new BigDecimal("10000"), new BigDecimal("1000"));

        limit.change(new BigDecimal("20000"), new BigDecimal("2000"));

        assertThat(limit.getDailyLimit()).isEqualByComparingTo("20000");
        assertThat(limit.getPerTransactionLimit()).isEqualByComparingTo("2000");
    }

    @Test
    void changeRejectsPerTransactionAboveDaily() {
        CurrencyLimit limit = new CurrencyLimit(CHF, new BigDecimal("10000"), new BigDecimal("1000"));

        assertThatThrownBy(() -> limit.change(new BigDecimal("5000"), new BigDecimal("6000")))
                .isInstanceOf(InvalidLimitsException.class);

        assertThat(limit.getDailyLimit()).isEqualByComparingTo("10000");
        assertThat(limit.getPerTransactionLimit()).isEqualByComparingTo("1000");
    }

    @Test
    void changeAllowsPerTransactionEqualToDaily() {
        CurrencyLimit limit = new CurrencyLimit(CHF, new BigDecimal("10000"), new BigDecimal("1000"));

        limit.change(new BigDecimal("3000"), new BigDecimal("3000"));

        assertThat(limit.getPerTransactionLimit()).isEqualByComparingTo("3000");
    }
}
