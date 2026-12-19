package com.example.leavescheduler.service;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.LeaveBalanceRepository;
import com.example.leavescheduler.repository.LeaveCreditRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Periodic leave crediting.
 *
 * Assumed policy (edit leave types in the admin screen to change it):
 * on the 1st of each month every active user gets each active leave type's
 * {@code monthlyCredit} added to their balance, capped at {@code maxBalance}.
 * A month is credited at most once per user and type.
 */
@Service
public class CreditService {

    private static final Logger log = LoggerFactory.getLogger(CreditService.class);

    private final UserRepository users;
    private final LeaveTypeRepository leaveTypes;
    private final LeaveBalanceRepository balances;
    private final LeaveCreditRepository credits;
    private final NotificationService notifications;

    public CreditService(UserRepository users, LeaveTypeRepository leaveTypes, LeaveBalanceRepository balances,
                         LeaveCreditRepository credits, NotificationService notifications) {
        this.users = users;
        this.leaveTypes = leaveTypes;
        this.balances = balances;
        this.credits = credits;
        this.notifications = notifications;
    }

    /** Credits {@code month} for everyone. Returns how many users received a credit. */
    @Transactional
    public int creditMonth(YearMonth month) {
        String period = month.toString();
        List<LeaveType> types = leaveTypes.findByActiveTrueOrderByName();
        int usersCredited = 0;
        for (User user : users.findByActiveTrue()) {
            Map<Long, LeaveBalance> userBalances = balances.findByUserOrderByLeaveTypeName(user).stream()
                    .collect(Collectors.toMap(b -> b.getLeaveType().getId(), Function.identity()));
            List<String> lines = new ArrayList<>();
            for (LeaveType type : types) {
                if (credits.existsByUserAndLeaveTypeAndPeriod(user, type, period)) {
                    continue;
                }
                LeaveBalance b = userBalances.get(type.getId());
                if (b == null) {
                    b = balances.save(new LeaveBalance(user, type, BigDecimal.ZERO));
                }
                BigDecimal room = type.getMaxBalance().subtract(b.getBalance()).max(BigDecimal.ZERO);
                BigDecimal add = type.getMonthlyCredit().min(room);
                b.setBalance(b.getBalance().add(add));
                credits.save(new LeaveCredit(user, type, period, add));
                lines.add(String.format("  %-12s +%s  (new balance %s%s)", type.getName(),
                        add.stripTrailingZeros().toPlainString(), b.getBalance().stripTrailingZeros().toPlainString(),
                        add.compareTo(type.getMonthlyCredit()) < 0 ? ", capped at maximum" : ""));
            }
            if (!lines.isEmpty()) {
                usersCredited++;
                notifications.send(List.of(user.getEmail()), "[Leave Scheduler] Leave credited for " + period,
                        "Hello " + user.getFullName() + ",\n\nYour leave for " + period + " has been credited:\n\n"
                                + String.join("\n", lines) + "\n\n-- Leave Scheduler");
            }
        }
        log.info("Leave credit for {}: {} user(s) credited", period, usersCredited);
        return usersCredited;
    }
}
