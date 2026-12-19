package com.example.leavescheduler.service;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.LeaveBalanceRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class UserService {

    private final UserRepository users;
    private final LeaveTypeRepository leaveTypes;
    private final LeaveBalanceRepository balances;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;

    public UserService(UserRepository users, LeaveTypeRepository leaveTypes, LeaveBalanceRepository balances,
                       PasswordEncoder encoder, NotificationService notifications) {
        this.users = users;
        this.leaveTypes = leaveTypes;
        this.balances = balances;
        this.encoder = encoder;
        this.notifications = notifications;
    }

    /** Self-registration: always creates an EMPLOYEE. An admin can promote later. */
    public User register(RegistrationForm form) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new LeaveException("The two passwords do not match.");
        }
        String email = form.getEmail().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new LeaveException("An account with this e-mail already exists.");
        }
        User u = new User();
        u.setFullName(form.getFullName().trim());
        u.setEmail(email);
        u.setDepartment(form.getDepartment());
        u.setRole(Role.EMPLOYEE);
        u.setPassword(encoder.encode(form.getPassword()));
        if (form.getManagerId() != null) {
            u.setManager(approverById(form.getManagerId()));
        }
        users.save(u);
        ensureBalances(u);
        notifications.send(List.of(u.getEmail()), "[Leave Scheduler] Welcome",
                "Hello " + u.getFullName() + ",\n\nYour Leave Scheduler account has been created."
                        + "\nLog in with " + u.getEmail() + ".\n\n-- Leave Scheduler");
        return u;
    }

    public User save(UserForm form) {
        String email = form.getEmail().trim().toLowerCase();
        User u;
        if (form.getId() == null) {
            if (form.getPassword() == null || form.getPassword().length() < 6) {
                throw new LeaveException("A new user needs a password of at least 6 characters.");
            }
            if (users.existsByEmailIgnoreCase(email)) {
                throw new LeaveException("An account with this e-mail already exists.");
            }
            u = new User();
        } else {
            u = getUser(form.getId());
            users.findByEmailIgnoreCase(email).filter(other -> !other.getId().equals(u.getId()))
                    .ifPresent(other -> { throw new LeaveException("Another account already uses this e-mail."); });
        }
        u.setFullName(form.getFullName().trim());
        u.setEmail(email);
        u.setDepartment(form.getDepartment());
        u.setRole(form.getRole());
        u.setActive(form.isActive());
        if (form.getManagerId() != null) {
            if (form.getManagerId().equals(u.getId())) {
                throw new LeaveException("A user cannot be their own superior.");
            }
            u.setManager(approverById(form.getManagerId()));
        } else {
            u.setManager(null);
        }
        if (form.getPassword() != null && !form.getPassword().isBlank()) {
            if (form.getPassword().length() < 6) {
                throw new LeaveException("Password must be at least 6 characters.");
            }
            u.setPassword(encoder.encode(form.getPassword()));
        }
        users.save(u);
        ensureBalances(u);
        return u;
    }

    public void changePassword(User user, String current, String newPassword, String confirm) {
        User u = getUser(user.getId());
        if (!encoder.matches(current, u.getPassword())) {
            throw new LeaveException("Your current password is wrong.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new LeaveException("The new password must be at least 6 characters.");
        }
        if (!newPassword.equals(confirm)) {
            throw new LeaveException("The new passwords do not match.");
        }
        u.setPassword(encoder.encode(newPassword));
        notifications.send(List.of(u.getEmail()), "[Leave Scheduler] Password changed",
                "Hello " + u.getFullName() + ",\n\nYour password was just changed. If this was not you, "
                        + "contact the administrator.\n\n-- Leave Scheduler");
    }

    /** Make sure the user has a balance row for every active leave type. */
    public void ensureBalances(User u) {
        for (LeaveType t : leaveTypes.findByActiveTrueOrderByName()) {
            if (balances.findByUserAndLeaveType(u, t).isEmpty()) {
                balances.save(new LeaveBalance(u, t, BigDecimal.ZERO));
            }
        }
    }

    /** Admin correction of a balance (e.g. opening balance for an existing employee). */
    public void setBalance(Long userId, Long leaveTypeId, BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new LeaveException("Balance cannot be negative.");
        }
        User u = getUser(userId);
        LeaveType t = leaveTypes.findById(leaveTypeId).orElseThrow(() -> new LeaveException("Unknown leave type."));
        LeaveBalance b = balances.findByUserAndLeaveType(u, t).orElseGet(() -> new LeaveBalance(u, t, BigDecimal.ZERO));
        b.setBalance(value);
        balances.save(b);
    }

    @Transactional(readOnly = true)
    public User getUser(Long id) {
        return users.findById(id).orElseThrow(() -> new LeaveException("User not found."));
    }

    @Transactional(readOnly = true)
    public User byEmail(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow(() -> new LeaveException("User not found."));
    }

    @Transactional(readOnly = true)
    public List<User> approvers() {
        return users.findByRoleInAndActiveTrueOrderByFullName(List.of(Role.MANAGER, Role.ADMIN));
    }

    @Transactional(readOnly = true)
    public List<User> all() {
        return users.findAllByOrderByFullName();
    }

    @Transactional(readOnly = true)
    public List<LeaveBalance> balancesOf(User u) {
        return balances.findByUserOrderByLeaveTypeName(u);
    }

    private User approverById(Long id) {
        User m = getUser(id);
        if (m.getRole() == Role.EMPLOYEE || !m.isActive()) {
            throw new LeaveException("The chosen superior must be an active manager or admin.");
        }
        return m;
    }
}
