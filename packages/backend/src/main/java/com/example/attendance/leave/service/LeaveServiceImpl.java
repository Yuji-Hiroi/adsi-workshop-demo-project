package com.example.attendance.leave.service;

import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.domain.BusinessDayCalculator;
import com.example.attendance.leave.dto.LeaveRequestCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class LeaveServiceImpl implements LeaveService {

    private static final List<LeaveRequestStatus> PENDING_STATUSES = List.of(
            LeaveRequestStatus.PENDING,
            LeaveRequestStatus.CANCEL_PENDING
    );

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeRepository employeeRepository;
    private final LeaveGrantService leaveGrantService;

    public LeaveServiceImpl(LeaveRequestRepository leaveRequestRepository,
                            EmployeeRepository employeeRepository,
                            LeaveGrantService leaveGrantService) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeRepository = employeeRepository;
        this.leaveGrantService = leaveGrantService;
    }

    @Override
    public LeaveRequestResponse create(UUID requesterId, LeaveRequestCreateRequest request) {
        Employee requester = employeeRepository.findById(requesterId)
                .orElseThrow(() -> new IllegalArgumentException("社員が見つかりません"));

        validateCreateRequest(request, requester);

        BigDecimal consumedDays = calculateConsumedDays(request);
        BigDecimal remaining = leaveGrantService.getRemainingDays(requesterId);
        if (remaining.compareTo(consumedDays) < 0) {
            throw new IllegalStateException("有給残日数が不足しています");
        }

        boolean isAutoApprove = requester.isManager();
        LeaveRequestStatus status = isAutoApprove ? LeaveRequestStatus.APPROVED : LeaveRequestStatus.PENDING;

        LeaveRequest leaveRequest = LeaveRequest.builder()
                .id(UuidCreator.getTimeOrderedEpoch())
                .requester(requester)
                .approver(isAutoApprove ? requester : null)
                .startDate(request.startDate())
                .endDate(request.endDate())
                .leaveType(request.leaveType())
                .consumedDays(consumedDays)
                .reason(request.reason())
                .status(status)
                .build();

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveRequestResponse> findByRequester(UUID requesterId, LeaveRequestStatus status) {
        List<LeaveRequest> requests = (status != null)
                ? leaveRequestRepository.findByRequesterIdAndStatus(requesterId, status)
                : leaveRequestRepository.findByRequesterId(requesterId);
        return requests.stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PendingLeaveResponse> findPending(UUID managerId) {
        Employee manager = employeeRepository.findById(managerId)
                .orElseThrow(() -> new IllegalArgumentException("社員が見つかりません"));
        UUID departmentId = manager.getDepartment().getId();
        List<LeaveRequest> requests = leaveRequestRepository
                .findByDepartmentAndStatuses(departmentId, PENDING_STATUSES);
        return requests.stream().map(this::toPendingResponse).toList();
    }

    @Override
    public LeaveRequestResponse approve(UUID leaveRequestId, UUID approverId, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("承認できるのはPENDING状態の申請のみです");
        }
        Employee approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new IllegalArgumentException("承認者が見つかりません"));
        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setApprover(approver);
        return toResponse(leaveRequestRepository.save(request));
    }

    @Override
    public LeaveRequestResponse reject(UUID leaveRequestId, UUID approverId, String reason, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("却下できるのはPENDING状態の申請のみです");
        }
        Employee approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new IllegalArgumentException("承認者が見つかりません"));
        request.setStatus(LeaveRequestStatus.REJECTED);
        request.setApprover(approver);
        return toResponse(leaveRequestRepository.save(request));
    }

    @Override
    public LeaveRequestResponse withdraw(UUID leaveRequestId, UUID requesterId, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (!request.getRequester().getId().equals(requesterId)) {
            throw new IllegalArgumentException("本人の申請のみ取り下げできます");
        }
        if (request.getStatus() != LeaveRequestStatus.PENDING) {
            throw new IllegalStateException("取り下げできるのはPENDING状態の申請のみです");
        }
        request.setStatus(LeaveRequestStatus.WITHDRAWN);
        return toResponse(leaveRequestRepository.save(request));
    }

    @Override
    public LeaveRequestResponse cancelRequest(UUID leaveRequestId, UUID requesterId, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (!request.getRequester().getId().equals(requesterId)) {
            throw new IllegalArgumentException("本人の申請のみ取り消し申請できます");
        }
        if (request.getStatus() != LeaveRequestStatus.APPROVED) {
            throw new IllegalStateException("取り消し申請できるのはAPPROVED状態の申請のみです");
        }
        request.setStatus(LeaveRequestStatus.CANCEL_PENDING);
        return toResponse(leaveRequestRepository.save(request));
    }

    @Override
    public LeaveRequestResponse approveCancel(UUID leaveRequestId, UUID approverId, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (request.getStatus() != LeaveRequestStatus.CANCEL_PENDING) {
            throw new IllegalStateException("取り消し承認できるのはCANCEL_PENDING状態の申請のみです");
        }
        Employee approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new IllegalArgumentException("承認者が見つかりません"));
        request.setStatus(LeaveRequestStatus.CANCELLED);
        request.setApprover(approver);
        return toResponse(leaveRequestRepository.save(request));
    }

    @Override
    public LeaveRequestResponse rejectCancel(UUID leaveRequestId, UUID approverId, Long version) {
        LeaveRequest request = findAndValidateVersion(leaveRequestId, version);
        if (request.getStatus() != LeaveRequestStatus.CANCEL_PENDING) {
            throw new IllegalStateException("取り消し却下できるのはCANCEL_PENDING状態の申請のみです");
        }
        Employee approver = employeeRepository.findById(approverId)
                .orElseThrow(() -> new IllegalArgumentException("承認者が見つかりません"));
        request.setStatus(LeaveRequestStatus.APPROVED);
        request.setApprover(approver);
        return toResponse(leaveRequestRepository.save(request));
    }

    private void validateCreateRequest(LeaveRequestCreateRequest request, Employee requester) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new IllegalArgumentException("終了日は開始日以降にしてください");
        }
        if (request.startDate().isBefore(request.endDate()) && request.leaveType() != LeaveType.FULL_DAY) {
            throw new IllegalArgumentException("一括申請は全日休のみ選択できます");
        }

        List<LeaveRequest> overlapping = leaveRequestRepository.findOverlapping(
                requester.getId(), request.startDate(), request.endDate());
        if (!overlapping.isEmpty()) {
            throw new IllegalStateException("指定期間に既に有給申請があります");
        }
    }

    private BigDecimal calculateConsumedDays(LeaveRequestCreateRequest request) {
        if (request.leaveType() == LeaveType.AM_HALF || request.leaveType() == LeaveType.PM_HALF) {
            return new BigDecimal("0.5");
        }
        long businessDays = BusinessDayCalculator.countBusinessDays(request.startDate(), request.endDate());
        return new BigDecimal(businessDays);
    }

    private LeaveRequest findAndValidateVersion(UUID leaveRequestId, Long version) {
        LeaveRequest request = leaveRequestRepository.findById(leaveRequestId)
                .orElseThrow(() -> new IllegalArgumentException("申請が見つかりません"));
        if (!request.getVersion().equals(version)) {
            throw new IllegalStateException("データが更新されています。再度取得してください");
        }
        return request;
    }

    private LeaveRequestResponse toResponse(LeaveRequest request) {
        String approverName = request.getApprover() != null ? request.getApprover().getName() : null;
        return new LeaveRequestResponse(
                request.getId(),
                request.getStartDate(),
                request.getEndDate(),
                request.getLeaveType(),
                request.getConsumedDays(),
                request.getReason(),
                request.getStatus(),
                approverName,
                request.getCreatedAt()
        );
    }

    private PendingLeaveResponse toPendingResponse(LeaveRequest request) {
        return new PendingLeaveResponse(
                request.getId(),
                request.getRequester().getId(),
                request.getRequester().getName(),
                request.getStartDate(),
                request.getEndDate(),
                request.getLeaveType(),
                request.getConsumedDays(),
                request.getReason(),
                request.getStatus(),
                request.getCreatedAt()
        );
    }
}
