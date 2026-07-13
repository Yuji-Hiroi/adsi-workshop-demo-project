package com.example.attendance.leave.service;

import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.entity.LeaveGrant;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveGrantRepository;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveGrantServiceTest {

    @Mock
    private LeaveGrantRepository leaveGrantRepository;

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @InjectMocks
    private LeaveGrantServiceImpl leaveGrantService;

    private UUID employeeId;
    private Employee employee;
    private Department department;

    @BeforeEach
    void setUp() {
        employeeId = UUID.randomUUID();
        department = Department.builder()
                .id(UUID.randomUUID())
                .name("開発部")
                .build();
        employee = Employee.builder()
                .id(employeeId)
                .name("田中太郎")
                .email("tanaka@example.com")
                .department(department)
                .role(Role.EMPLOYEE)
                .hireDate(LocalDate.of(2020, 4, 1))
                .build();
    }

    @Test
    @DisplayName("有効な付与が2件ある社員: 合計付与日数が正しい")
    void getBalance_twoValidGrants_returnsTotalGrantedDays() {
        var grant2025 = createGrant(2025, new BigDecimal("10.0"),
                LocalDate.of(2025, 4, 1), LocalDate.of(2027, 3, 31));
        var grant2026 = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant2025, grant2026));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of());

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.totalGrantedDays()).isEqualByComparingTo(new BigDecimal("21.0"));
        assertThat(result.usedDays()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.remainingDays()).isEqualByComparingTo(new BigDecimal("21.0"));
    }

    @Test
    @DisplayName("失効済みの付与は計算に含まれない")
    void getBalance_expiredGrant_notIncluded() {
        var validGrant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(validGrant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of());

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.totalGrantedDays()).isEqualByComparingTo(new BigDecimal("11.0"));
    }

    @Test
    @DisplayName("APPROVED分が消化済みに含まれる")
    void getBalance_approvedRequest_countedAsUsed() {
        var grant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));
        var request = createRequest(LeaveRequestStatus.APPROVED, new BigDecimal("3.0"));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of(request));

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.usedDays()).isEqualByComparingTo(new BigDecimal("3.0"));
        assertThat(result.remainingDays()).isEqualByComparingTo(new BigDecimal("8.0"));
    }

    @Test
    @DisplayName("PENDING分も仮引き当てされる")
    void getBalance_pendingRequest_countedAsUsed() {
        var grant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));
        var request = createRequest(LeaveRequestStatus.PENDING, new BigDecimal("2.0"));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of(request));

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.usedDays()).isEqualByComparingTo(new BigDecimal("2.0"));
        assertThat(result.remainingDays()).isEqualByComparingTo(new BigDecimal("9.0"));
    }

    @Test
    @DisplayName("CANCEL_PENDING分も消化済みに含まれる")
    void getBalance_cancelPendingRequest_countedAsUsed() {
        var grant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));
        var request = createRequest(LeaveRequestStatus.CANCEL_PENDING, new BigDecimal("1.0"));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of(request));

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.usedDays()).isEqualByComparingTo(new BigDecimal("1.0"));
    }

    @Test
    @DisplayName("WITHDRAWN/REJECTED/CANCELLEDは消化に含まれない")
    void getBalance_terminalStatuses_notCounted() {
        var grant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of());

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.usedDays()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.remainingDays()).isEqualByComparingTo(new BigDecimal("11.0"));
    }

    @Test
    @DisplayName("付与がない社員は全て0")
    void getBalance_noGrants_allZero() {
        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of());
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of());

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        assertThat(result.totalGrantedDays()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.usedDays()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.remainingDays()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.grants()).isEmpty();
    }

    @Test
    @DisplayName("expiringDays: 今年度末に失効する繰越分の残日数が正しい")
    void getBalance_expiringDays_calculatedCorrectly() {
        // 2025年度付与 → 2027/3/31 失効（今年度末に失効する繰越分）
        var grant2025 = createGrant(2025, new BigDecimal("10.0"),
                LocalDate.of(2025, 4, 1), LocalDate.of(2027, 3, 31));
        // 2026年度付与 → 2028/3/31 失効（まだ失効しない）
        var grant2026 = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));
        // 2025年度付与分から 7 日消化済み
        var request = createRequest(LeaveRequestStatus.APPROVED, new BigDecimal("7.0"));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant2025, grant2026));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of(request));

        LeaveBalanceResponse result = leaveGrantService.getBalance(employeeId);

        // 2025年度: 10 - 7 = 3 日残り → 今年度末失効
        assertThat(result.expiringDays()).isEqualByComparingTo(new BigDecimal("3.0"));
    }

    @Test
    @DisplayName("getRemainingDays: 残日数を直接取得できる")
    void getRemainingDays_returnsCorrectValue() {
        var grant = createGrant(2026, new BigDecimal("11.0"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31));
        var request = createRequest(LeaveRequestStatus.APPROVED, new BigDecimal("3.0"));

        when(leaveGrantRepository.findValidGrants(eq(employeeId), any(LocalDate.class)))
                .thenReturn(List.of(grant));
        when(leaveRequestRepository.findByEmployeeAndStatuses(eq(employeeId), any()))
                .thenReturn(List.of(request));

        BigDecimal remaining = leaveGrantService.getRemainingDays(employeeId);

        assertThat(remaining).isEqualByComparingTo(new BigDecimal("8.0"));
    }

    private LeaveGrant createGrant(int fiscalYear, BigDecimal grantedDays,
                                   LocalDate grantDate, LocalDate expiryDate) {
        return LeaveGrant.builder()
                .id(UUID.randomUUID())
                .employee(employee)
                .fiscalYear(fiscalYear)
                .grantedDays(grantedDays)
                .grantDate(grantDate)
                .expiryDate(expiryDate)
                .build();
    }

    private LeaveRequest createRequest(LeaveRequestStatus status, BigDecimal consumedDays) {
        return LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 1))
                .endDate(LocalDate.of(2026, 7, 1))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(consumedDays)
                .reason("テスト")
                .status(status)
                .build();
    }
}
