package com.example.attendance.leave;

import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.entity.Role;
import com.example.attendance.leave.entity.LeaveGrant;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LeaveIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private MockHttpSession employeeSession;
    private MockHttpSession managerSession;
    private UUID employeeId;
    private UUID managerId;

    @BeforeEach
    void setUp() throws Exception {
        var dept = new Department();
        dept.setId(UUID.randomUUID());
        dept.setName("テスト部");
        entityManager.persist(dept);

        var employee = new Employee();
        employee.setId(UUID.randomUUID());
        employee.setName("テスト社員");
        employee.setEmail("test-leave@example.com");
        employee.setPassword(passwordEncoder.encode("password123"));
        employee.setDepartment(dept);
        employee.setRole(Role.EMPLOYEE);
        employee.setManager(false);
        employee.setHireDate(LocalDate.of(2020, 4, 1));
        entityManager.persist(employee);
        employeeId = employee.getId();

        var manager = new Employee();
        manager.setId(UUID.randomUUID());
        manager.setName("テスト上長");
        manager.setEmail("test-leave-mgr@example.com");
        manager.setPassword(passwordEncoder.encode("password123"));
        manager.setDepartment(dept);
        manager.setRole(Role.EMPLOYEE);
        manager.setManager(true);
        manager.setHireDate(LocalDate.of(2018, 4, 1));
        entityManager.persist(manager);
        managerId = manager.getId();

        // 有給付与（2026年度 14日）
        var grant = new LeaveGrant();
        grant.setId(UUID.randomUUID());
        grant.setEmployee(employee);
        grant.setFiscalYear(2026);
        grant.setGrantedDays(new BigDecimal("14.0"));
        grant.setGrantDate(LocalDate.of(2026, 4, 1));
        grant.setExpiryDate(LocalDate.of(2028, 3, 31));
        entityManager.persist(grant);

        entityManager.flush();

        // ログインセッション
        employeeSession = login("test-leave@example.com", "password123");
        managerSession = login("test-leave-mgr@example.com", "password123");
    }

    @Test
    @DisplayName("申請→承認→残日数反映の一連フロー")
    void fullFlow_createApproveCheckBalance() throws Exception {
        // 1. 残日数確認: 14日
        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", employeeId.toString())
                        .session(employeeSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDays", is(14.0)));

        // 2. 有給申請（1日）
        String createResponse = mockMvc.perform(post("/api/leaves")
                        .param("employeeId", employeeId.toString())
                        .session(employeeSession)
                        .with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("""
                            {
                                "startDate": "2026-08-03",
                                "endDate": "2026-08-03",
                                "leaveType": "FULL_DAY",
                                "reason": "私用のため"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("PENDING")))
                .andExpect(jsonPath("$.consumedDays").value(1))
                .andReturn().getResponse().getContentAsString();

        // 3. PENDING分が仮引き当てされている
        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", employeeId.toString())
                        .session(employeeSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDays", is(13.0)));

        // 4. 上長が承認
        String leaveId = com.jayway.jsonpath.JsonPath.read(createResponse, "$.id");
        mockMvc.perform(patch("/api/leaves/" + leaveId + "/approve")
                        .param("approverId", managerId.toString())
                        .param("version", "0")
                        .session(managerSession)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("APPROVED")));

        // 5. 残日数は変わらず13日（APPROVEDも消化扱い）
        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", employeeId.toString())
                        .session(employeeSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingDays", is(13.0)));
    }

    @Test
    @DisplayName("上長が申請すると即APPROVED")
    void managerCreate_autoApproved() throws Exception {
        // 上長にも付与データが必要
        var managerEntity = entityManager.find(Employee.class, managerId);
        var grant = new LeaveGrant();
        grant.setId(UUID.randomUUID());
        grant.setEmployee(managerEntity);
        grant.setFiscalYear(2026);
        grant.setGrantedDays(new BigDecimal("16.0"));
        grant.setGrantDate(LocalDate.of(2026, 4, 1));
        grant.setExpiryDate(LocalDate.of(2028, 3, 31));
        entityManager.persist(grant);
        entityManager.flush();

        mockMvc.perform(post("/api/leaves")
                        .param("employeeId", managerId.toString())
                        .session(managerSession)
                        .with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content("""
                            {
                                "startDate": "2026-08-04",
                                "endDate": "2026-08-04",
                                "leaveType": "FULL_DAY",
                                "reason": "私用"
                            }
                            """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("APPROVED")));
    }

    private MockHttpSession login(String email, String password) throws Exception {
        var result = mockMvc.perform(post("/api/auth/login")
                        .with(csrf())
                        .contentType(APPLICATION_JSON)
                        .content(String.format("""
                            {"email": "%s", "password": "%s"}
                            """, email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) Objects.requireNonNull(result.getRequest().getSession());
    }
}
