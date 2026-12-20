package com.palak.insurance.reporting;

import com.palak.insurance.reporting.application.ReportingService;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PercentTest {

    private static BigDecimal percent(String part, String whole) throws Exception {
        Method m = ReportingService.class.getDeclaredMethod("percent", BigDecimal.class, BigDecimal.class);
        m.setAccessible(true);
        return (BigDecimal) m.invoke(null, new BigDecimal(part), whole == null ? null : new BigDecimal(whole));
    }

    @Test
    void roundsToOneDecimal() throws Exception {
        assertThat(percent("500", "1000")).isEqualByComparingTo("50.0");
        assertThat(percent("2", "3")).isEqualByComparingTo("66.7");
    }

    @Test
    void nothingToDivideByGivesNull() throws Exception {
        assertThat(percent("5", "0")).isNull();
        assertThat(percent("5", null)).isNull();
    }
}
