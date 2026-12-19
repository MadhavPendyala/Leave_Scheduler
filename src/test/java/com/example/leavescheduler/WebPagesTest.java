package com.example.leavescheduler;

import com.example.leavescheduler.model.LeaveApplication;
import com.example.leavescheduler.repository.HolidayRepository;
import com.example.leavescheduler.repository.LeaveApplicationRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Renders every page for each role, so template mistakes fail the build. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WebPagesTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired LeaveTypeRepository leaveTypes;
    @Autowired LeaveApplicationRepository applications;
    @Autowired HolidayRepository holidays;

    @Test
    void publicPagesAndLogin() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/")).andExpect(status().is3xxRedirection());
        mvc.perform(formLogin("/login").user("email", "employee@example.com").password("password"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(formLogin("/login").user("email", "employee@example.com").password("bad"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void registerPostCreatesAccount() throws Exception {
        mvc.perform(post("/register").with(csrf())
                        .param("fullName", "Web User").param("email", "web@example.com")
                        .param("password", "secret1").param("confirmPassword", "secret1"))
                .andExpect(redirectedUrl("/login"));
        assertThat(users.existsByEmailIgnoreCase("web@example.com")).isTrue();
    }

    @Test
    @WithUserDetails("employee@example.com")
    void employeeAppliesAndSeesPages() throws Exception {
        LocalDate monday = LocalDate.now().plusWeeks(3).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        holidays.deleteAll();  // so the chosen Tuesday is always a working day
        LocalDate day = monday.plusDays(1);
        Long casual = leaveTypes.findByActiveTrueOrderByName().get(0).getId();
        mvc.perform(post("/leave/apply").with(csrf())
                        .param("leaveTypeId", casual.toString())
                        .param("fromDate", day.toString()).param("toDate", day.toString())
                        .param("reason", "Doctor").param("superiorEmail", "manager@example.com"))
                .andExpect(status().is3xxRedirection());
        LeaveApplication a = applications.findAll().get(0);

        for (String url : new String[]{"/", "/leave/apply", "/leave/history", "/leave/" + a.getId(),
                "/holidays", "/profile"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/approvals")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users")).andExpect(status().isForbidden());
        // Validation error re-renders the form.
        mvc.perform(post("/leave/apply").with(csrf()).param("reason", ""))
                .andExpect(status().isOk()).andExpect(view().name("employee/apply"));
    }

    @Test
    @WithUserDetails("manager@example.com")
    void managerPages() throws Exception {
        for (String url : new String[]{"/", "/approvals", "/reports", "/reports/summary", "/holidays", "/profile",
                "/reports/csv?from=2026-01-01&to=2026-12-31"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(get("/admin/users")).andExpect(status().isForbidden());
    }

    @Test
    @WithUserDetails("admin@example.com")
    void adminPages() throws Exception {
        Long empId = users.findByEmailIgnoreCase("employee@example.com").orElseThrow().getId();
        for (String url : new String[]{"/", "/approvals", "/reports", "/reports/summary", "/admin/users",
                "/admin/users/new", "/admin/users/" + empId, "/admin/leave-types", "/holidays"}) {
            mvc.perform(get(url)).andExpect(status().isOk());
        }
        mvc.perform(post("/admin/credit-now").with(csrf())).andExpect(redirectedUrl("/admin/leave-types"));
        mvc.perform(post("/admin/holidays").with(csrf()).param("date", "2030-03-03").param("name", "Test"))
                .andExpect(redirectedUrl("/holidays?year=2030"));
    }
}
