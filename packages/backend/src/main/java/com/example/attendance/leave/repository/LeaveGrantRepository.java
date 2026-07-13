package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LeaveGrantRepository extends JpaRepository<LeaveGrant, UUID> {

    List<LeaveGrant> findByEmployeeId(UUID employeeId);

    @Query("SELECT g FROM LeaveGrant g WHERE g.employee.id = :employeeId AND g.expiryDate >= :today")
    List<LeaveGrant> findValidGrants(@Param("employeeId") UUID employeeId, @Param("today") LocalDate today);

    @Query("SELECT g FROM LeaveGrant g WHERE g.expiryDate >= :today")
    List<LeaveGrant> findAllValidGrants(@Param("today") LocalDate today);
}
