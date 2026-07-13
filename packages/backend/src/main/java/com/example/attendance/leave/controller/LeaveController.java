package com.example.attendance.leave.controller;

import com.example.attendance.leave.dto.LeaveBalanceAllResponse;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.dto.LeaveRejectRequest;
import com.example.attendance.leave.dto.LeaveRequestCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.service.LeaveGrantService;
import com.example.attendance.leave.service.LeaveService;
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
@RequestMapping("/api/leaves")
public class LeaveController {

    private final LeaveService leaveService;
    private final LeaveGrantService leaveGrantService;

    public LeaveController(LeaveService leaveService, LeaveGrantService leaveGrantService) {
        this.leaveService = leaveService;
        this.leaveGrantService = leaveGrantService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LeaveRequestResponse create(@RequestParam UUID employeeId,
                                       @Valid @RequestBody LeaveRequestCreateRequest request) {
        return leaveService.create(employeeId, request);
    }

    @GetMapping
    public List<LeaveRequestResponse> findByRequester(@RequestParam UUID employeeId,
                                                      @RequestParam(required = false) LeaveRequestStatus status) {
        return leaveService.findByRequester(employeeId, status);
    }

    @GetMapping("/pending")
    public List<PendingLeaveResponse> findPending(@RequestParam UUID managerId) {
        return leaveService.findPending(managerId);
    }

    @PatchMapping("/{id}/approve")
    public LeaveRequestResponse approve(@PathVariable UUID id,
                                        @RequestParam UUID approverId,
                                        @RequestParam Long version) {
        return leaveService.approve(id, approverId, version);
    }

    @PatchMapping("/{id}/reject")
    public LeaveRequestResponse reject(@PathVariable UUID id,
                                       @RequestParam UUID approverId,
                                       @Valid @RequestBody LeaveRejectRequest request,
                                       @RequestParam Long version) {
        return leaveService.reject(id, approverId, request.reason(), version);
    }

    @PatchMapping("/{id}/withdraw")
    public LeaveRequestResponse withdraw(@PathVariable UUID id,
                                         @RequestParam UUID requesterId,
                                         @RequestParam Long version) {
        return leaveService.withdraw(id, requesterId, version);
    }

    @PatchMapping("/{id}/cancel")
    public LeaveRequestResponse cancelRequest(@PathVariable UUID id,
                                              @RequestParam UUID requesterId,
                                              @RequestParam Long version) {
        return leaveService.cancelRequest(id, requesterId, version);
    }

    @PatchMapping("/{id}/approve-cancel")
    public LeaveRequestResponse approveCancel(@PathVariable UUID id,
                                              @RequestParam UUID approverId,
                                              @RequestParam Long version) {
        return leaveService.approveCancel(id, approverId, version);
    }

    @PatchMapping("/{id}/reject-cancel")
    public LeaveRequestResponse rejectCancel(@PathVariable UUID id,
                                             @RequestParam UUID approverId,
                                             @RequestParam Long version) {
        return leaveService.rejectCancel(id, approverId, version);
    }

    @GetMapping("/balance")
    public LeaveBalanceResponse getBalance(@RequestParam UUID employeeId) {
        return leaveGrantService.getBalance(employeeId);
    }

    @GetMapping("/balance/all")
    public LeaveBalanceAllResponse getAllBalances(@RequestParam(required = false) UUID departmentId) {
        return leaveGrantService.getAllBalances(departmentId);
    }
}
