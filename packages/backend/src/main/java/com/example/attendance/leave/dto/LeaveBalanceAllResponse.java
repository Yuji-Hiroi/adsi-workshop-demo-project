package com.example.attendance.leave.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record LeaveBalanceAllResponse(
        List<EmployeeBalance> balances
) {
    public record EmployeeBalance(
            UUID employeeId,
            String employeeName,
            String departmentName,
            BigDecimal totalGrantedDays,
            BigDecimal usedDays,
            BigDecimal remainingDays
    ) {}
}
