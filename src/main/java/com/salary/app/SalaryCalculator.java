package com.salary.app;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

public class SalaryCalculator {
    private final HolidayCalendarLoader.HolidayCalendar holidayCalendar = new HolidayCalendarLoader().load();

    public SalaryMetrics calculate(SalaryConfig config, Instant sessionStart, Instant nowInstant) {
        BigDecimal perHour = calcPerHour(config, nowInstant);
        BigDecimal perMinute = perHour.divide(new BigDecimal("60"), 10, RoundingMode.HALF_UP);
        BigDecimal perSecond = perMinute.divide(new BigDecimal("60"), 10, RoundingMode.HALF_UP);

        long sessionSeconds = Math.max(0, Duration.between(sessionStart, nowInstant).getSeconds());
        BigDecimal sessionEarned = perSecond.multiply(BigDecimal.valueOf(sessionSeconds));

        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, ZoneId.systemDefault());
        long workedTodaySeconds = workedSecondsToday(
                config.startTime(),
                config.endTime(),
                config.lunchBreakEnabled(),
                config.lunchStart(),
                config.lunchEnd(),
                now
        );
        BigDecimal todayEarned = perSecond.multiply(BigDecimal.valueOf(workedTodaySeconds));

        return new SalaryMetrics(perSecond, perMinute, perHour, sessionEarned, todayEarned);
    }

    private BigDecimal calcPerHour(SalaryConfig c, Instant nowInstant) {
        BigDecimal workHours = safePositive(c.workHoursPerDay(), new BigDecimal("8"));
        BigDecimal salary = c.salary() == null ? BigDecimal.ZERO : c.salary();
        if ("日薪".equals(c.mode())) {
            return salary.divide(workHours, 10, RoundingMode.HALF_UP);
        }
        BigDecimal workDays = resolveWorkDaysPerMonth(c, nowInstant);
        return salary.divide(workDays, 10, RoundingMode.HALF_UP)
                .divide(workHours, 10, RoundingMode.HALF_UP);
    }

    public MonthWorkdaySummary summarizeCurrentMonth(SalaryConfig config, Instant nowInstant) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.ofInstant(nowInstant, zone);
        LocalDate first = today.withDayOfMonth(1);
        LocalDate last = today.withDayOfMonth(today.lengthOfMonth());

        String restPattern = normalizeRestPattern(config.restPattern());
        int weeklyRestDays = 0;
        int statutoryHolidays = 0;
        int workdays = 0;

        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            boolean restDay = isWeeklyRestDay(date.getDayOfWeek(), restPattern);
            boolean statutoryHoliday = isStatutoryHoliday(date);
            boolean makeupWorkday = isMakeupWorkday(date);

            if (restDay && !makeupWorkday) {
                weeklyRestDays++;
            }
            if (statutoryHoliday) {
                statutoryHolidays++;
            }
            if ((!restDay || makeupWorkday) && !statutoryHoliday) {
                workdays++;
            }
        }

        return new MonthWorkdaySummary(today.getYear(), today.getMonthValue(), last.getDayOfMonth(), weeklyRestDays, statutoryHolidays, workdays, restPattern);
    }

    private BigDecimal resolveWorkDaysPerMonth(SalaryConfig c, Instant nowInstant) {
        MonthWorkdaySummary summary = summarizeCurrentMonth(c, nowInstant);
        return BigDecimal.valueOf(summary.workdays());
    }

    private String normalizeRestPattern(String pattern) {
        if (pattern == null || pattern.isBlank()) return "双休";
        return switch (pattern.trim()) {
            case "单休", "双休", "无休" -> pattern.trim();
            default -> "双休";
        };
    }

    private boolean isWeeklyRestDay(DayOfWeek dayOfWeek, String restPattern) {
        return switch (restPattern) {
            case "无休" -> false;
            case "单休" -> dayOfWeek == DayOfWeek.SUNDAY;
            default -> dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
        };
    }

    private boolean isStatutoryHoliday(LocalDate date) {
        if (holidayCalendar.fixedHolidays().contains(MonthDay.from(date))) {
            return true;
        }
        return holidayCalendar.holidays().stream().anyMatch(range -> range.contains(date));
    }

    private boolean isMakeupWorkday(LocalDate date) {
        return holidayCalendar.makeupDays().stream().anyMatch(range -> range.contains(date));
    }

    private BigDecimal safePositive(BigDecimal value, BigDecimal fallback) {
        if (value == null || value.compareTo(BigDecimal.ZERO) <= 0) {
            return fallback;
        }
        return value;
    }

    private long workedSecondsToday(LocalTime start, LocalTime end, boolean lunchEnabled, LocalTime lunchStart, LocalTime lunchEnd, LocalDateTime now) {
        LocalTime startTime = start == null ? LocalTime.of(9, 0) : start;
        LocalTime endTime = end == null ? LocalTime.of(18, 0) : end;
        if (!endTime.isAfter(startTime)) {
            endTime = startTime.plusHours(8);
        }

        LocalDate date = now.toLocalDate();
        LocalDateTime startDt = LocalDateTime.of(date, startTime);
        LocalDateTime endDt = LocalDateTime.of(date, endTime);

        LocalDateTime effectiveNow;
        if (now.isBefore(startDt)) {
            effectiveNow = startDt;
        } else if (now.isAfter(endDt)) {
            effectiveNow = endDt;
        } else {
            effectiveNow = now;
        }

        long total = Duration.between(startDt, effectiveNow).getSeconds();
        if (total <= 0 || !lunchEnabled) {
            return Math.max(total, 0);
        }

        LocalTime lunchS = lunchStart == null ? LocalTime.of(12, 0) : lunchStart;
        LocalTime lunchE = lunchEnd == null ? LocalTime.of(13, 30) : lunchEnd;
        if (!lunchE.isAfter(lunchS)) {
            return total;
        }

        LocalDateTime lunchStartDt = LocalDateTime.of(date, lunchS);
        LocalDateTime lunchEndDt = LocalDateTime.of(date, lunchE);

        LocalDateTime overlapStart = max(startDt, lunchStartDt);
        LocalDateTime overlapEnd = min(effectiveNow, lunchEndDt);

        if (overlapEnd.isAfter(overlapStart)) {
            long breakSeconds = Duration.between(overlapStart, overlapEnd).getSeconds();
            total -= breakSeconds;
        }

        return Math.max(total, 0);
    }

    private LocalDateTime max(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private LocalDateTime min(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }

    public record MonthWorkdaySummary(int year, int month, int daysInMonth, int weeklyRestDays, int statutoryHolidays, int workdays, String restPattern) {}

    private record DateRange(LocalDate start, LocalDate end) {
        boolean contains(LocalDate date) {
            return !date.isBefore(start) && !date.isAfter(end);
        }
    }
}
