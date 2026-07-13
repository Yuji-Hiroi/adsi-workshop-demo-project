package com.example.attendance.leave.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;

public final class BusinessDayCalculator {

    private BusinessDayCalculator() {}

    public static long countBusinessDays(LocalDate startInclusive, LocalDate endInclusive) {
        long count = 0;
        LocalDate date = startInclusive;
        while (!date.isAfter(endInclusive)) {
            DayOfWeek dow = date.getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                count++;
            }
            date = date.plusDays(1);
        }
        return count;
    }
}
