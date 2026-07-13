package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.entity.LeaveType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record LeaveRequestResponse(
        UUID id,
        LocalDate startDate,
        LocalDate endDate,
        LeaveType leaveType,
        BigDecimal consumedDays,
        String reason,
        LeaveRequestStatus status,
        String approverName,
        Instant createdAt
) {}
