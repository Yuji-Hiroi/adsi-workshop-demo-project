package com.example.attendance.attendance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ClockOutRequest(
    @NotNull UUID employeeId,
    @Size(max = 255) String memo
) {}
