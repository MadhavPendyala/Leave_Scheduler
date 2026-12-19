package com.example.leavescheduler.service;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.LeaveApplicationRepository;
import com.example.leavescheduler.repository.LeaveBalanceRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class ReportService {

    /** One row of the yearly summary: a user, and per leave type the days taken and the balance left. */
    public record SummaryRow(User user, Map<Long, BigDecimal> taken, Map<Long, BigDecimal> balance,
                             BigDecimal totalTaken, long pendingCount) {}

    private final LeaveApplicationRepository applications;
    private final LeaveBalanceRepository balances;
    private final LeaveTypeRepository leaveTypes;
    private final UserRepository users;

    public ReportService(LeaveApplicationRepository applications, LeaveBalanceRepository balances,
                         LeaveTypeRepository leaveTypes, UserRepository users) {
        this.applications = applications;
        this.balances = balances;
        this.leaveTypes = leaveTypes;
        this.users = users;
    }

    /**
     * Applications whose leave overlaps [from, to], optionally filtered by status.
     * Managers only see their own team; admins see everyone.
     */
    public List<LeaveApplication> applications(User viewer, LocalDate from, LocalDate to, LeaveStatus status) {
        return applications.findInRange(from, to).stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> visibleTo(viewer, a.getApplicant()))
                .toList();
    }

    /** Leave taken (approved) per user and type in a calendar year, plus current balances. */
    public List<SummaryRow> yearlySummary(User viewer, int year) {
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);
        List<LeaveApplication> inYear = applications.findInRange(from, to);
        List<SummaryRow> rows = new ArrayList<>();
        for (User u : users.findAllByOrderByFullName()) {
            if (!visibleTo(viewer, u)) {
                continue;
            }
            Map<Long, BigDecimal> taken = new HashMap<>();
            long pending = 0;
            for (LeaveApplication a : inYear) {
                if (!a.getApplicant().getId().equals(u.getId())) continue;
                if (a.getStatus() == LeaveStatus.APPROVED) {
                    taken.merge(a.getLeaveType().getId(), a.getDays(), BigDecimal::add);
                } else if (a.getStatus() == LeaveStatus.PENDING) {
                    pending++;
                }
            }
            Map<Long, BigDecimal> bal = new HashMap<>();
            balances.findByUserOrderByLeaveTypeName(u).forEach(b -> bal.put(b.getLeaveType().getId(), b.getBalance()));
            BigDecimal total = taken.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            rows.add(new SummaryRow(u, taken, bal, total, pending));
        }
        return rows;
    }

    public List<LeaveType> leaveTypes() {
        return leaveTypes.findAll(org.springframework.data.domain.Sort.by("name"));
    }

    /** CSV export of an application list (opens in Excel). */
    public String toCsv(List<LeaveApplication> list) {
        StringBuilder sb = new StringBuilder(
                "Id,Employee,Email,Department,Leave type,From,To,Days,Status,Applied at,Decided by,Comment,Reason\n");
        for (LeaveApplication a : list) {
            sb.append(a.getId()).append(',')
              .append(csv(a.getApplicant().getFullName())).append(',')
              .append(csv(a.getApplicant().getEmail())).append(',')
              .append(csv(a.getApplicant().getDepartment())).append(',')
              .append(csv(a.getLeaveType().getName())).append(',')
              .append(a.getFromDate()).append(',')
              .append(a.getToDate()).append(',')
              .append(a.getDays().stripTrailingZeros().toPlainString()).append(',')
              .append(a.getStatus()).append(',')
              .append(a.getAppliedAt().withNano(0)).append(',')
              .append(csv(a.getDecidedBy() == null ? "" : a.getDecidedBy().getFullName())).append(',')
              .append(csv(a.getDecisionComment())).append(',')
              .append(csv(a.getReason())).append('\n');
        }
        return sb.toString();
    }

    private boolean visibleTo(User viewer, User subject) {
        if (viewer.getRole() == Role.ADMIN) return true;
        if (subject.getId().equals(viewer.getId())) return true;
        return subject.getManager() != null && subject.getManager().getId().equals(viewer.getId());
    }

    private static String csv(String s) {
        if (s == null) return "";
        String v = s.replace("\"", "\"\"").replace('\n', ' ').replace('\r', ' ');
        // Stop spreadsheet formula injection.
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v + "\"";
    }
}
