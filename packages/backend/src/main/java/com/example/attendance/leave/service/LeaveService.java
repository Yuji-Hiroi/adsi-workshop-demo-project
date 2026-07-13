package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.LeaveRequestCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequestStatus;

import java.util.List;
import java.util.UUID;

public interface LeaveService {

    LeaveRequestResponse create(UUID requesterId, LeaveRequestCreateRequest request);

    List<LeaveRequestResponse> findByRequester(UUID requesterId, LeaveRequestStatus status);

    List<PendingLeaveResponse> findPending(UUID managerId);

    LeaveRequestResponse approve(UUID leaveRequestId, UUID approverId, Long version);

    LeaveRequestResponse reject(UUID leaveRequestId, UUID approverId, String reason, Long version);

    LeaveRequestResponse withdraw(UUID leaveRequestId, UUID requesterId, Long version);

    LeaveRequestResponse cancelRequest(UUID leaveRequestId, UUID requesterId, Long version);

    LeaveRequestResponse approveCancel(UUID leaveRequestId, UUID approverId, Long version);

    LeaveRequestResponse rejectCancel(UUID leaveRequestId, UUID approverId, Long version);
}
