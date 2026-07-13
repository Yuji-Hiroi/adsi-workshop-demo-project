package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    List<LeaveRequest> findByRequesterId(UUID requesterId);

    List<LeaveRequest> findByRequesterIdAndStatus(UUID requesterId, LeaveRequestStatus status);

    @Query("SELECT r FROM LeaveRequest r WHERE r.requester.department.id = :departmentId AND r.status IN :statuses")
    List<LeaveRequest> findByDepartmentAndStatuses(
            @Param("departmentId") UUID departmentId,
            @Param("statuses") List<LeaveRequestStatus> statuses);

    @Query("SELECT r FROM LeaveRequest r WHERE r.requester.id = :employeeId AND r.status IN :statuses")
    List<LeaveRequest> findByEmployeeAndStatuses(
            @Param("employeeId") UUID employeeId,
            @Param("statuses") List<LeaveRequestStatus> statuses);

    @Query("SELECT r FROM LeaveRequest r WHERE r.requester.id = :employeeId " +
            "AND r.startDate <= :endDate AND r.endDate >= :startDate " +
            "AND r.status NOT IN ('REJECTED', 'WITHDRAWN', 'CANCELLED')")
    List<LeaveRequest> findOverlapping(
            @Param("employeeId") UUID employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
