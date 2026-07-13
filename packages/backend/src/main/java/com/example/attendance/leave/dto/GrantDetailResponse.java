package com.example.attendance.leave.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record GrantDetailResponse(
        int fiscalYear,
        BigDecimal grantedDays,
        BigDecimal remainingDays,
        LocalDate grantDate,
        LocalDate expiryDate
) {}
