package com.salary.app;

import java.math.BigDecimal;
import java.time.LocalTime;

public record SalaryConfig(
        String mode,
        BigDecimal salary,
        String restPattern,
        BigDecimal workDaysPerMonth,
        BigDecimal workHoursPerDay,
        LocalTime startTime,
        LocalTime endTime,
        boolean lunchBreakEnabled,
        LocalTime lunchStart,
        LocalTime lunchEnd,
        boolean compactMode
) {
}
