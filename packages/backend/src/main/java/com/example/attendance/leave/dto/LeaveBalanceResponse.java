package com.example.attendance.leave.dto;

import java.math.BigDecimal;
import java.util.List;

public record LeaveBalanceResponse(
        BigDecimal totalGrantedDays,
        BigDecimal usedDays,
        BigDecimal remainingDays,
        BigDecimal expiringDays,
        List<GrantDetailResponse> grants
) {}
