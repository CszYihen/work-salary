package com.salary.app;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class HolidayCalendarLoader {
    private static final String RESOURCE_PATH = "/com/salary/app/holiday-calendar.txt";

    public HolidayCalendar load() {
        try (InputStream in = HolidayCalendarLoader.class.getResourceAsStream(RESOURCE_PATH)) {
            if (in == null) {
                return HolidayCalendar.empty();
            }

            Set<MonthDay> fixedHolidays = new HashSet<>();
            List<DateRange> holidays = new ArrayList<>();
            List<DateRange> makeupDays = new ArrayList<>();

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }

                    String[] parts = trimmed.split("\\|");
                    if (parts.length < 2) {
                        continue;
                    }

                    if ("fixed".equals(parts[0]) && parts.length == 2) {
                        fixedHolidays.add(parseMonthDay(parts[1]));
                    } else if (("holiday".equals(parts[0]) || "makeup".equals(parts[0])) && parts.length == 3) {
                        String[] range = parts[2].split("~");
                        if (range.length == 2) {
                            DateRange r = new DateRange(LocalDate.parse(range[0]), LocalDate.parse(range[1]));
                            if ("holiday".equals(parts[0])) {
                                holidays.add(r);
                            } else {
                                makeupDays.add(r);
                            }
                        }
                    }
                }
            }

            return new HolidayCalendar(fixedHolidays, holidays, makeupDays);
        } catch (Exception ex) {
            return HolidayCalendar.empty();
        }
    }

    private MonthDay parseMonthDay(String value) {
        String[] parts = value.split("-");
        int month = Integer.parseInt(parts[0]);
        int day = Integer.parseInt(parts[1]);
        return MonthDay.of(month, day);
    }

    public record HolidayCalendar(Set<MonthDay> fixedHolidays, List<DateRange> holidays, List<DateRange> makeupDays) {
        static HolidayCalendar empty() {
            return new HolidayCalendar(Set.of(), List.of(), List.of());
        }
    }

    public record DateRange(LocalDate start, LocalDate end) {
        public boolean contains(LocalDate date) {
            return !date.isBefore(start) && !date.isAfter(end);
        }
    }
}
