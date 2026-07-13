package com.example.attendance.leave.controller;

import com.example.attendance.common.config.CorsConfig;
import com.example.attendance.common.config.SecurityConfig;
import com.example.attendance.leave.dto.GrantDetailResponse;
import com.example.attendance.leave.dto.LeaveBalanceAllResponse;
import com.example.attendance.leave.dto.LeaveBalanceResponse;
import com.example.attendance.leave.service.LeaveGrantService;
import com.example.attendance.leave.service.LeaveService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(
    controllers = LeaveController.class,
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE,
        classes = {SecurityConfig.class, CorsConfig.class}
    )
)
@Import(LeaveControllerBalanceTest.TestSecurityConfig.class)
@ActiveProfiles("test")
class LeaveControllerBalanceTest {

    @org.springframework.boot.test.context.TestConfiguration
    static class TestSecurityConfig {
        @Bean
        public SecurityFilterChain testSecurityFilterChain(HttpSecurity http) throws Exception {
            http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LeaveGrantService leaveGrantService;

    @MockitoBean
    private LeaveService leaveService;

    @Test
    @DisplayName("GET /api/leaves/balance: 残日数が正しく返される")
    void getBalance_returnsBalanceResponse() throws Exception {
        UUID employeeId = UUID.randomUUID();
        var balance = new LeaveBalanceResponse(
                new BigDecimal("21.0"),
                new BigDecimal("5.5"),
                new BigDecimal("15.5"),
                new BigDecimal("3.0"),
                List.of(
                        new GrantDetailResponse(2025, new BigDecimal("10.0"),
                                new BigDecimal("4.5"),
                                LocalDate.of(2025, 4, 1), LocalDate.of(2027, 3, 31)),
                        new GrantDetailResponse(2026, new BigDecimal("11.0"),
                                new BigDecimal("11.0"),
                                LocalDate.of(2026, 4, 1), LocalDate.of(2028, 3, 31))
                )
        );

        when(leaveGrantService.getBalance(any(UUID.class))).thenReturn(balance);

        mockMvc.perform(get("/api/leaves/balance")
                        .param("employeeId", employeeId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalGrantedDays").value(21.0))
                .andExpect(jsonPath("$.usedDays").value(5.5))
                .andExpect(jsonPath("$.remainingDays").value(15.5))
                .andExpect(jsonPath("$.expiringDays").value(3.0))
                .andExpect(jsonPath("$.grants").isArray())
                .andExpect(jsonPath("$.grants.length()").value(2));
    }

    @Test
    @DisplayName("GET /api/leaves/balance/all: 全社員の残日数一覧が返される")
    void getAllBalances_returnsAllBalances() throws Exception {
        var response = new LeaveBalanceAllResponse(List.of(
                new LeaveBalanceAllResponse.EmployeeBalance(
                        UUID.randomUUID(), "田中太郎", "開発部",
                        new BigDecimal("21.0"), new BigDecimal("5.0"), new BigDecimal("16.0")
                )
        ));

        when(leaveGrantService.getAllBalances(any())).thenReturn(response);

        mockMvc.perform(get("/api/leaves/balance/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balances").isArray())
                .andExpect(jsonPath("$.balances[0].employeeName").value("田中太郎"))
                .andExpect(jsonPath("$.balances[0].remainingDays").value(16.0));
    }
}
