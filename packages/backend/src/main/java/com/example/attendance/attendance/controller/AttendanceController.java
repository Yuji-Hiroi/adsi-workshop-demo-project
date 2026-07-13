package com.example.attendance.attendance.controller;

import com.example.attendance.attendance.dto.AttendanceHistoryResponse;
import com.example.attendance.attendance.dto.AttendanceRecordResponse;
import com.example.attendance.attendance.dto.ClockInRequest;
import com.example.attendance.attendance.dto.ClockOutRequest;
import com.example.attendance.attendance.dto.TeamMemberSummaryResponse;
import com.example.attendance.attendance.dto.TodayStatusResponse;
import com.example.attendance.attendance.dto.UpdateMemoRequest;
import com.example.attendance.attendance.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping(value = "/clock-in", params = "employeeId")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceRecordResponse clockInParam(@RequestParam UUID employeeId) {
        return attendanceService.clockIn(employeeId);
    }

    @PostMapping(value = "/clock-in", consumes = "application/json")
    @ResponseStatus(HttpStatus.CREATED)
    public AttendanceRecordResponse clockIn(@Valid @RequestBody ClockInRequest request) {
        return attendanceService.clockIn(request.employeeId(), request.memo());
    }

    @PostMapping(value = "/clock-out", params = "employeeId")
    public AttendanceRecordResponse clockOutParam(@RequestParam UUID employeeId) {
        return attendanceService.clockOut(employeeId);
    }

    @PostMapping(value = "/clock-out", consumes = "application/json")
    public AttendanceRecordResponse clockOut(@Valid @RequestBody ClockOutRequest request) {
        return attendanceService.clockOut(request.employeeId(), request.memo());
    }

    @PatchMapping("/{id}/memo")
    public AttendanceRecordResponse updateMemo(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateMemoRequest request) {
        return attendanceService.updateMemo(id, request.employeeId(), request.clockInMemo(), request.clockOutMemo());
    }

    @GetMapping("/today")
    public TodayStatusResponse getTodayStatus(@RequestParam UUID employeeId) {
        return attendanceService.getTodayStatus(employeeId);
    }

    @GetMapping("/history")
    public AttendanceHistoryResponse getHistory(
            @RequestParam UUID employeeId,
            @RequestParam String month) {
        return attendanceService.getHistory(employeeId, month);
    }

    @GetMapping("/team")
    public List<TeamMemberSummaryResponse> getTeamAttendance(
            @RequestParam UUID managerId,
            @RequestParam String month) {
        return attendanceService.getTeamAttendance(managerId, month);
    }

    @GetMapping("/all")
    public List<TeamMemberSummaryResponse> getAllAttendance(
            @RequestParam String month,
            @RequestParam(required = false) UUID departmentId) {
        return attendanceService.getAllAttendance(month, departmentId);
    }
}
