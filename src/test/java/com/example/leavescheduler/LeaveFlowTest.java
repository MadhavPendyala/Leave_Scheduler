package com.example.leavescheduler;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.*;
import com.example.leavescheduler.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class LeaveFlowTest {

    @Autowired LeaveService leaveService;
    @Autowired CreditService creditService;
    @Autowired HolidayService holidayService;
    @Autowired UserService userService;
    @Autowired UserRepository users;
    @Autowired LeaveTypeRepository leaveTypes;
    @Autowired LeaveBalanceRepository balances;
    @Autowired HolidayRepository holidays;
    @Autowired LeaveApplicationRepository applications;

    User employee, manager, admin;
    LeaveType casual;
    LocalDate monday;

    @BeforeEach
    void setUp() {
        holidays.deleteAll();
        employee = users.findByEmailIgnoreCase("employee@example.com").orElseThrow();
        manager = users.findByEmailIgnoreCase("manager@example.com").orElseThrow();
        admin = users.findByEmailIgnoreCase("admin@example.com").orElseThrow();
        casual = leaveTypes.findAll().stream().filter(t -> t.getName().equals("Casual")).findFirst().orElseThrow();
        monday = LocalDate.now().plusWeeks(2).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private LeaveRequest request(LocalDate from, LocalDate to) {
        LeaveRequest r = new LeaveRequest();
        r.setLeaveTypeId(casual.getId());
        r.setFromDate(from);
        r.setToDate(to);
        r.setReason("Family function");
        r.setContactAddress("Kolkata");
        r.setSuperiorEmail(manager.getEmail());
        return r;
    }

    private BigDecimal balance(User u) {
        return balances.findByUserAndLeaveType(u, casual).orElseThrow().getBalance();
    }

    @Test
    void workingDaysSkipWeekendsAndHolidays() {
        // Mon..Sun = 5 working days; a holiday on Wednesday makes it 4.
        assertThat(holidayService.workingDays(monday, monday.plusDays(6))).isEqualByComparingTo("5");
        holidayService.add(monday.plusDays(2), "Test holiday");
        assertThat(holidayService.workingDays(monday, monday.plusDays(6))).isEqualByComparingTo("4");
    }

    @Test
    void applyThenApproveDeductsBalance() {
        LeaveApplication a = leaveService.apply(employee, request(monday, monday.plusDays(1)));
        assertThat(a.getStatus()).isEqualTo(LeaveStatus.PENDING);
        assertThat(a.getDays()).isEqualByComparingTo("2");
        // Balance is only reserved while pending, not deducted.
        assertThat(balance(employee)).isEqualByComparingTo("5");
        assertThat(leaveService.available(employee, casual)).isEqualByComparingTo("3");

        assertThat(leaveService.pendingFor(manager)).extracting(LeaveApplication::getId).contains(a.getId());
        leaveService.approve(manager, a.getId(), "Enjoy");
        assertThat(a.getStatus()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(a.getDecidedBy()).isEqualTo(manager);
        assertThat(balance(employee)).isEqualByComparingTo("3");
    }

    @Test
    void cannotApplyForMoreThanAvailable() {
        // Two weeks = 10 working days, balance is 5.
        assertThatThrownBy(() -> leaveService.apply(employee, request(monday, monday.plusDays(11))))
                .isInstanceOf(LeaveException.class).hasMessageContaining("Not enough");
    }

    @Test
    void cannotOverlapAnExistingApplication() {
        leaveService.apply(employee, request(monday, monday));
        assertThatThrownBy(() -> leaveService.apply(employee, request(monday, monday.plusDays(1))))
                .isInstanceOf(LeaveException.class).hasMessageContaining("already have");
    }

    @Test
    void withdrawOnlyWhilePending() {
        LeaveApplication a = leaveService.apply(employee, request(monday, monday));
        leaveService.withdraw(employee, a.getId());
        assertThat(a.getStatus()).isEqualTo(LeaveStatus.WITHDRAWN);

        LeaveApplication b = leaveService.apply(employee, request(monday.plusDays(1), monday.plusDays(1)));
        leaveService.approve(manager, b.getId(), null);
        assertThatThrownBy(() -> leaveService.withdraw(employee, b.getId()))
                .isInstanceOf(LeaveException.class).hasMessageContaining("not yet approved");
    }

    @Test
    void onlyTheSuperiorOrAdminCanDecide() {
        LeaveApplication a = leaveService.apply(employee, request(monday, monday));
        User other = new User();
        other.setFullName("Other Manager");
        other.setEmail("other@example.com");
        other.setPassword("x");
        other.setRole(Role.MANAGER);
        users.save(other);

        assertThatThrownBy(() -> leaveService.approve(employee, a.getId(), null)).isInstanceOf(LeaveException.class);
        assertThatThrownBy(() -> leaveService.approve(other, a.getId(), null)).isInstanceOf(LeaveException.class);
        assertThatThrownBy(() -> leaveService.reject(manager, a.getId(), " "))
                .isInstanceOf(LeaveException.class).hasMessageContaining("reason");
        leaveService.reject(admin, a.getId(), "Project deadline");
        assertThat(a.getStatus()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(balance(employee)).isEqualByComparingTo("5");
    }

    @Test
    void monthlyCreditIsCappedAndNeverDoubled() {
        YearMonth m = YearMonth.now();
        creditService.creditMonth(m);
        assertThat(balance(employee)).isEqualByComparingTo("6");
        creditService.creditMonth(m);  // running again changes nothing
        assertThat(balance(employee)).isEqualByComparingTo("6");

        userService.setBalance(employee.getId(), casual.getId(), new BigDecimal("11.5"));
        creditService.creditMonth(m.plusMonths(1));
        assertThat(balance(employee)).isEqualByComparingTo("12");  // max for Casual
    }

    @Test
    void oldPendingApplicationsAreAutoApproved() {
        LeaveApplication a = leaveService.apply(employee, request(monday, monday));
        a.setAppliedAt(LocalDateTime.now().minusDays(4));
        assertThat(leaveService.autoApprove(3)).isEqualTo(1);
        assertThat(a.getStatus()).isEqualTo(LeaveStatus.APPROVED);
        assertThat(a.getDecidedBy()).isNull();
        assertThat(balance(employee)).isEqualByComparingTo("4");
    }

    @Test
    void registerCreatesEmployeeWithBalances() {
        RegistrationForm f = new RegistrationForm();
        f.setFullName("New Person");
        f.setEmail("New@Example.com");
        f.setPassword("secret1");
        f.setConfirmPassword("secret1");
        f.setManagerId(manager.getId());
        User u = userService.register(f);
        assertThat(u.getRole()).isEqualTo(Role.EMPLOYEE);
        assertThat(u.getEmail()).isEqualTo("new@example.com");
        assertThat(userService.balancesOf(u)).hasSize(3);
        assertThatThrownBy(() -> userService.register(f)).hasMessageContaining("already exists");
    }

    @Test
    void changePasswordChecksCurrentPassword() {
        assertThatThrownBy(() -> userService.changePassword(employee, "wrong", "newpass", "newpass"))
                .hasMessageContaining("current password");
        userService.changePassword(employee, "password", "newpass", "newpass");
    }
}
