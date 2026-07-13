package com.example.attendance.leave.service;

import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.leave.dto.LeaveRequestCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.example.attendance.employee.repository.EmployeeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private LeaveGrantService leaveGrantService;

    @InjectMocks
    private LeaveServiceImpl leaveService;

    private UUID employeeId;
    private UUID managerId;
    private Employee employee;
    private Employee manager;
    private Department department;

    @BeforeEach
    void setUp() {
        employeeId = UUID.randomUUID();
        managerId = UUID.randomUUID();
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
                .isManager(false)
                .hireDate(LocalDate.of(2020, 4, 1))
                .build();
        manager = Employee.builder()
                .id(managerId)
                .name("鈴木課長")
                .email("suzuki@example.com")
                .department(department)
                .role(Role.EMPLOYEE)
                .isManager(true)
                .hireDate(LocalDate.of(2018, 4, 1))
                .build();
    }

    @Test
    @DisplayName("全日休1日申請: PENDINGで作成、consumedDays=1.0")
    void create_fullDayOneDay_pendingWithOneDayConsumed() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 14),
                LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY,
                "私用のため");

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(leaveGrantService.getRemainingDays(employeeId)).thenReturn(new BigDecimal("10.0"));
        when(leaveRequestRepository.findOverlapping(eq(employeeId), any(), any())).thenReturn(List.of());
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.create(employeeId, request);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.PENDING);
        assertThat(result.consumedDays()).isEqualByComparingTo(new BigDecimal("1.0"));
    }

    @Test
    @DisplayName("半日休（AM_HALF）: consumedDays=0.5")
    void create_amHalf_halfDayConsumed() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 14),
                LocalDate.of(2026, 7, 14),
                LeaveType.AM_HALF,
                "通院のため");

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(leaveGrantService.getRemainingDays(employeeId)).thenReturn(new BigDecimal("10.0"));
        when(leaveRequestRepository.findOverlapping(eq(employeeId), any(), any())).thenReturn(List.of());
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.create(employeeId, request);

        assertThat(result.consumedDays()).isEqualByComparingTo(new BigDecimal("0.5"));
    }

    @Test
    @DisplayName("一括申請（月〜金5日）: consumedDays=営業日数")
    void create_bulkWeekdays_businessDaysConsumed() {
        // 2026-07-13 Mon to 2026-07-17 Fri = 5 business days
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 17),
                LeaveType.FULL_DAY,
                "夏季休暇");

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(leaveGrantService.getRemainingDays(employeeId)).thenReturn(new BigDecimal("10.0"));
        when(leaveRequestRepository.findOverlapping(eq(employeeId), any(), any())).thenReturn(List.of());
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.create(employeeId, request);

        assertThat(result.consumedDays()).isEqualByComparingTo(new BigDecimal("5.0"));
    }

    @Test
    @DisplayName("一括申請で半日休を指定: バリデーションエラー")
    void create_bulkWithHalfDay_throwsException() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 15),
                LeaveType.AM_HALF,
                "テスト");

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));

        assertThatThrownBy(() -> leaveService.create(employeeId, request))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("同日に全日休が既にある: 重複エラー")
    void create_overlappingFullDay_throwsException() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 14),
                LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY,
                "テスト");

        var existing = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .status(LeaveRequestStatus.PENDING)
                .build();

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(leaveRequestRepository.findOverlapping(eq(employeeId), any(), any())).thenReturn(List.of(existing));

        assertThatThrownBy(() -> leaveService.create(employeeId, request))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("残日数不足: エラー")
    void create_insufficientBalance_throwsException() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 13),
                LocalDate.of(2026, 7, 17),
                LeaveType.FULL_DAY,
                "テスト");

        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(leaveGrantService.getRemainingDays(employeeId)).thenReturn(new BigDecimal("3.0"));
        when(leaveRequestRepository.findOverlapping(eq(employeeId), any(), any())).thenReturn(List.of());

        assertThatThrownBy(() -> leaveService.create(employeeId, request))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("上長が申請: 即APPROVED")
    void create_manager_autoApproved() {
        var request = new LeaveRequestCreateRequest(
                LocalDate.of(2026, 7, 14),
                LocalDate.of(2026, 7, 14),
                LeaveType.FULL_DAY,
                "私用");

        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveGrantService.getRemainingDays(managerId)).thenReturn(new BigDecimal("10.0"));
        when(leaveRequestRepository.findOverlapping(eq(managerId), any(), any())).thenReturn(List.of());
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.create(managerId, request);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.APPROVED);
    }

    @Test
    @DisplayName("approve: PENDING → APPROVED")
    void approve_pending_becomesApproved() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.approve(requestId, managerId, 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.APPROVED);
        assertThat(result.approverName()).isEqualTo("鈴木課長");
    }

    @Test
    @DisplayName("approve: PENDING以外 → エラー")
    void approve_notPending_throwsException() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .status(LeaveRequestStatus.APPROVED)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));

        assertThatThrownBy(() -> leaveService.approve(requestId, managerId, 0L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("reject: PENDING → REJECTED")
    void reject_pending_becomesRejected() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.reject(requestId, managerId, "業務上の都合", 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.REJECTED);
    }

    @Test
    @DisplayName("withdraw: PENDING → WITHDRAWN（本人のみ）")
    void withdraw_pending_becomesWithdrawn() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.withdraw(requestId, employeeId, 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.WITHDRAWN);
    }

    @Test
    @DisplayName("withdraw: 他人の申請 → 例外")
    void withdraw_otherPerson_throwsException() {
        UUID requestId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .status(LeaveRequestStatus.PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));

        assertThatThrownBy(() -> leaveService.withdraw(requestId, otherId, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("cancelRequest: APPROVED → CANCEL_PENDING")
    void cancelRequest_approved_becomesCancelPending() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.APPROVED)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.cancelRequest(requestId, employeeId, 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.CANCEL_PENDING);
    }

    @Test
    @DisplayName("approveCancel: CANCEL_PENDING → CANCELLED")
    void approveCancel_cancelPending_becomesCancelled() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.CANCEL_PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.approveCancel(requestId, managerId, 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.CANCELLED);
    }

    @Test
    @DisplayName("rejectCancel: CANCEL_PENDING → APPROVEDに戻る")
    void rejectCancel_cancelPending_becomesApproved() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .startDate(LocalDate.of(2026, 7, 14))
                .endDate(LocalDate.of(2026, 7, 14))
                .leaveType(LeaveType.FULL_DAY)
                .consumedDays(new BigDecimal("1.0"))
                .reason("私用")
                .status(LeaveRequestStatus.CANCEL_PENDING)
                .version(0L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(i -> i.getArgument(0));

        LeaveRequestResponse result = leaveService.rejectCancel(requestId, managerId, 0L);

        assertThat(result.status()).isEqualTo(LeaveRequestStatus.APPROVED);
    }

    @Test
    @DisplayName("楽観ロックバージョン不一致: エラー")
    void approve_versionMismatch_throwsException() {
        UUID requestId = UUID.randomUUID();
        var leaveRequest = LeaveRequest.builder()
                .id(requestId)
                .requester(employee)
                .status(LeaveRequestStatus.PENDING)
                .version(1L)
                .build();

        when(leaveRequestRepository.findById(requestId)).thenReturn(Optional.of(leaveRequest));

        assertThatThrownBy(() -> leaveService.approve(requestId, managerId, 0L))
                .isInstanceOf(IllegalStateException.class);
    }
}
