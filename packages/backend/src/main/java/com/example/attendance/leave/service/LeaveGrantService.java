package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.LeaveBalanceAllResponse;
import com.example.attendance.leave.dto.LeaveBalanceResponse;

import java.math.BigDecimal;
import java.util.UUID;

public interface LeaveGrantService {

    LeaveBalanceResponse getBalance(UUID employeeId);

    LeaveBalanceAllResponse getAllBalances(UUID departmentId);

    BigDecimal getRemainingDays(UUID employeeId);
}
