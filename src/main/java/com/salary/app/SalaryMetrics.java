package com.salary.app;

import java.math.BigDecimal;

public record SalaryMetrics(
        BigDecimal perSecond,
        BigDecimal perMinute,
        BigDecimal perHour,
        BigDecimal sessionEarned,
        BigDecimal todayEarned
) {
}
