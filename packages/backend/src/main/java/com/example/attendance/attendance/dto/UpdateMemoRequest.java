package com.example.attendance.attendance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record UpdateMemoRequest(
    @NotNull UUID employeeId,
    @Size(max = 255) String clockInMemo,
    @Size(max = 255) String clockOutMemo
) {}
