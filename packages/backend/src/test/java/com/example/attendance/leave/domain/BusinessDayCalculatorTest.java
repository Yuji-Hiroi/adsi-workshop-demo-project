package com.example.attendance.leave.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessDayCalculatorTest {

    @Test
    @DisplayName("平日のみの期間: 月〜金で5営業日")
    void calculate_weekdaysOnly_returnsAllDays() {
        // 2026-07-13 is Monday, 2026-07-17 is Friday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 17));
        assertThat(result).isEqualTo(5);
    }

    @Test
    @DisplayName("土日を含む期間: 金〜月で2営業日")
    void calculate_includesWeekend_excludesSatSun() {
        // 2026-07-17 is Friday, 2026-07-20 is Monday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 17),
                LocalDate.of(2026, 7, 20));
        assertThat(result).isEqualTo(2);
    }

    @Test
    @DisplayName("開始日が土曜の場合: 土〜火で2営業日")
    void calculate_startOnSaturday_countsFromMonday() {
        // 2026-07-18 is Saturday, 2026-07-21 is Tuesday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 18),
                LocalDate.of(2026, 7, 21));
        assertThat(result).isEqualTo(2);
    }

    @Test
    @DisplayName("同日指定（平日）: 1営業日")
    void calculate_sameDayWeekday_returnsOne() {
        // 2026-07-13 is Monday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 13));
        assertThat(result).isEqualTo(1);
    }

    @Test
    @DisplayName("同日指定（土曜）: 0営業日")
    void calculate_sameDaySaturday_returnsZero() {
        // 2026-07-18 is Saturday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 18),
                LocalDate.of(2026, 7, 18));
        assertThat(result).isEqualTo(0);
    }

    @Test
    @DisplayName("同日指定（日曜）: 0営業日")
    void calculate_sameDaySunday_returnsZero() {
        // 2026-07-19 is Sunday
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 19),
                LocalDate.of(2026, 7, 19));
        assertThat(result).isEqualTo(0);
    }

    @Test
    @DisplayName("2週間の期間: 10営業日")
    void calculate_twoWeeks_returnsTenDays() {
        // 2026-07-13 Mon to 2026-07-24 Fri
        long result = BusinessDayCalculator.countBusinessDays(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 24));
        assertThat(result).isEqualTo(10);
    }
}
