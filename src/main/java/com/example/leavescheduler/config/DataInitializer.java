package com.example.leavescheduler.config;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.HolidayRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import com.example.leavescheduler.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Seeds an empty database with leave types, a few holidays and three demo users
 * (one per role). Runs only when the users table is empty.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository users;
    private final LeaveTypeRepository leaveTypes;
    private final HolidayRepository holidays;
    private final PasswordEncoder encoder;
    private final UserService userService;
    private final boolean seedDemoUsers;

    public DataInitializer(UserRepository users, LeaveTypeRepository leaveTypes, HolidayRepository holidays,
                           PasswordEncoder encoder, UserService userService,
                           @Value("${app.seed.demo-users:true}") boolean seedDemoUsers) {
        this.users = users;
        this.leaveTypes = leaveTypes;
        this.holidays = holidays;
        this.encoder = encoder;
        this.userService = userService;
        this.seedDemoUsers = seedDemoUsers;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (leaveTypes.count() == 0) {
            // Assumed policy: 1 casual + 1 sick + 1.5 earned days per month.
            leaveTypes.save(new LeaveType("Casual", new BigDecimal("1.00"), new BigDecimal("12.00")));
            leaveTypes.save(new LeaveType("Sick", new BigDecimal("1.00"), new BigDecimal("24.00")));
            leaveTypes.save(new LeaveType("Earned", new BigDecimal("1.50"), new BigDecimal("45.00")));
        }
        if (holidays.count() == 0) {
            int y = LocalDate.now().getYear();
            for (int year : new int[]{y, y + 1}) {
                holidays.save(new Holiday(LocalDate.of(year, 1, 1), "New Year's Day"));
                holidays.save(new Holiday(LocalDate.of(year, 1, 26), "Republic Day"));
                holidays.save(new Holiday(LocalDate.of(year, 5, 1), "Labour Day"));
                holidays.save(new Holiday(LocalDate.of(year, 8, 15), "Independence Day"));
                holidays.save(new Holiday(LocalDate.of(year, 10, 2), "Gandhi Jayanti"));
                holidays.save(new Holiday(LocalDate.of(year, 12, 25), "Christmas"));
            }
        }
        if (seedDemoUsers && users.count() == 0) {
            User admin = user("Asha Admin", "admin@example.com", Role.ADMIN, "Administration", null);
            User manager = user("Manoj Manager", "manager@example.com", Role.MANAGER, "Engineering", admin);
            user("Esha Employee", "employee@example.com", Role.EMPLOYEE, "Engineering", manager);
            log.info("Demo users created: admin@example.com / manager@example.com / employee@example.com, password 'password'");
        }
    }

    private User user(String name, String email, Role role, String dept, User manager) {
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        u.setRole(role);
        u.setDepartment(dept);
        u.setManager(manager);
        u.setPassword(encoder.encode("password"));
        users.save(u);
        userService.ensureBalances(u);
        // Opening balance so the demo has something to apply against.
        for (LeaveType t : leaveTypes.findByActiveTrueOrderByName()) {
            userService.setBalance(u.getId(), t.getId(), new BigDecimal("5"));
        }
        return u;
    }
}
