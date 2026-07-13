package com.example.attendance.leave.service;

import com.example.attendance.leave.dto.GrantDetailResponse;
import com.example.attendance.leave.dto.LeaveBalanceAllResponse;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.entity.LeaveGrant;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.repository.LeaveGrantRepository;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LeaveGrantServiceImpl implements LeaveGrantService {

    private static final List<LeaveRequestStatus> CONSUMING_STATUSES = List.of(
            LeaveRequestStatus.PENDING,
            LeaveRequestStatus.APPROVED,
            LeaveRequestStatus.CANCEL_PENDING
    );

    private final LeaveGrantRepository leaveGrantRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    public LeaveGrantServiceImpl(LeaveGrantRepository leaveGrantRepository,
                                 LeaveRequestRepository leaveRequestRepository) {
        this.leaveGrantRepository = leaveGrantRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Override
    public LeaveBalanceResponse getBalance(UUID employeeId) {
        LocalDate today = LocalDate.now();
        List<LeaveGrant> validGrants = leaveGrantRepository.findValidGrants(employeeId, today);
        BigDecimal usedDays = calculateUsedDays(employeeId);

        BigDecimal totalGrantedDays = validGrants.stream()
                .map(LeaveGrant::getGrantedDays)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal remainingDays = totalGrantedDays.subtract(usedDays).max(BigDecimal.ZERO);

        // expiringDays: 今年度末（3/31）に失効する付与分の残日数
        LocalDate fiscalYearEnd = getFiscalYearEnd(today);
        BigDecimal expiringDays = calculateExpiringDays(validGrants, usedDays, fiscalYearEnd);

        List<GrantDetailResponse> grants = buildGrantDetails(validGrants, usedDays);

        return new LeaveBalanceResponse(totalGrantedDays, usedDays, remainingDays, expiringDays, grants);
    }

    @Override
    public LeaveBalanceAllResponse getAllBalances(UUID departmentId) {
        LocalDate today = LocalDate.now();
        List<LeaveGrant> allGrants = leaveGrantRepository.findAllValidGrants(today);

        Map<UUID, List<LeaveGrant>> grantsByEmployee = allGrants.stream()
                .collect(Collectors.groupingBy(g -> g.getEmployee().getId()));

        List<LeaveBalanceAllResponse.EmployeeBalance> balances = grantsByEmployee.entrySet().stream()
                .filter(entry -> departmentId == null ||
                        entry.getValue().get(0).getEmployee().getDepartment().getId().equals(departmentId))
                .map(entry -> {
                    UUID empId = entry.getKey();
                    List<LeaveGrant> grants = entry.getValue();
                    BigDecimal totalGranted = grants.stream()
                            .map(LeaveGrant::getGrantedDays)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    BigDecimal used = calculateUsedDays(empId);
                    BigDecimal remaining = totalGranted.subtract(used).max(BigDecimal.ZERO);
                    var emp = grants.get(0).getEmployee();
                    return new LeaveBalanceAllResponse.EmployeeBalance(
                            empId,
                            emp.getName(),
                            emp.getDepartment().getName(),
                            totalGranted,
                            used,
                            remaining
                    );
                })
                .toList();

        return new LeaveBalanceAllResponse(balances);
    }

    @Override
    public BigDecimal getRemainingDays(UUID employeeId) {
        LocalDate today = LocalDate.now();
        List<LeaveGrant> validGrants = leaveGrantRepository.findValidGrants(employeeId, today);
        BigDecimal totalGrantedDays = validGrants.stream()
                .map(LeaveGrant::getGrantedDays)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal usedDays = calculateUsedDays(employeeId);
        return totalGrantedDays.subtract(usedDays).max(BigDecimal.ZERO);
    }

    private BigDecimal calculateUsedDays(UUID employeeId) {
        List<LeaveRequest> consumingRequests = leaveRequestRepository
                .findByEmployeeAndStatuses(employeeId, CONSUMING_STATUSES);
        return consumingRequests.stream()
                .map(LeaveRequest::getConsumedDays)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private LocalDate getFiscalYearEnd(LocalDate today) {
        if (today.getMonthValue() >= 4) {
            return LocalDate.of(today.getYear() + 1, 3, 31);
        }
        return LocalDate.of(today.getYear(), 3, 31);
    }

    private BigDecimal calculateExpiringDays(List<LeaveGrant> validGrants, BigDecimal usedDays,
                                             LocalDate fiscalYearEnd) {
        // 失効日が今年度末以前の付与分（＝繰越分）を特定
        List<LeaveGrant> expiringGrants = validGrants.stream()
                .filter(g -> !g.getExpiryDate().isAfter(fiscalYearEnd))
                .sorted(Comparator.comparing(LeaveGrant::getExpiryDate))
                .toList();

        if (expiringGrants.isEmpty()) {
            return BigDecimal.ZERO;
        }

        // FIFO: 失効日が早い付与分から消化される
        BigDecimal remainingUsed = usedDays;
        BigDecimal expiringRemaining = BigDecimal.ZERO;

        for (LeaveGrant grant : validGrants.stream()
                .sorted(Comparator.comparing(LeaveGrant::getExpiryDate))
                .toList()) {
            BigDecimal grantDays = grant.getGrantedDays();
            if (remainingUsed.compareTo(grantDays) >= 0) {
                remainingUsed = remainingUsed.subtract(grantDays);
            } else {
                BigDecimal grantRemaining = grantDays.subtract(remainingUsed);
                remainingUsed = BigDecimal.ZERO;
                if (!grant.getExpiryDate().isAfter(fiscalYearEnd)) {
                    expiringRemaining = expiringRemaining.add(grantRemaining);
                }
            }
        }

        return expiringRemaining;
    }

    private List<GrantDetailResponse> buildGrantDetails(List<LeaveGrant> validGrants, BigDecimal usedDays) {
        var sorted = validGrants.stream()
                .sorted(Comparator.comparing(LeaveGrant::getExpiryDate))
                .toList();

        BigDecimal remainingUsed = usedDays;
        var result = new java.util.ArrayList<GrantDetailResponse>();

        for (LeaveGrant grant : sorted) {
            BigDecimal grantDays = grant.getGrantedDays();
            BigDecimal grantRemaining;
            if (remainingUsed.compareTo(grantDays) >= 0) {
                remainingUsed = remainingUsed.subtract(grantDays);
                grantRemaining = BigDecimal.ZERO;
            } else {
                grantRemaining = grantDays.subtract(remainingUsed);
                remainingUsed = BigDecimal.ZERO;
            }
            result.add(new GrantDetailResponse(
                    grant.getFiscalYear(),
                    grant.getGrantedDays(),
                    grantRemaining,
                    grant.getGrantDate(),
                    grant.getExpiryDate()
            ));
        }

        return List.copyOf(result);
    }
}
