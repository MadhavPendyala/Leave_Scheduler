package com.example.leavescheduler.service;

import com.example.leavescheduler.model.*;
import com.example.leavescheduler.repository.LeaveApplicationRepository;
import com.example.leavescheduler.repository.LeaveBalanceRepository;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * The leave workflow:
 * <pre>
 *   apply ──► PENDING ──approve──► APPROVED   (days are deducted from the balance here)
 *                │  └───reject───► REJECTED
 *                └─────withdraw──► WITHDRAWN  (only the applicant, only while pending)
 * </pre>
 * Every step e-mails the applicant and the superior.
 */
@Service
@Transactional
public class LeaveService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final LeaveApplicationRepository applications;
    private final LeaveBalanceRepository balances;
    private final LeaveTypeRepository leaveTypes;
    private final HolidayService holidayService;
    private final NotificationService notifications;

    public LeaveService(LeaveApplicationRepository applications, LeaveBalanceRepository balances,
                        LeaveTypeRepository leaveTypes, HolidayService holidayService,
                        NotificationService notifications) {
        this.applications = applications;
        this.balances = balances;
        this.leaveTypes = leaveTypes;
        this.holidayService = holidayService;
        this.notifications = notifications;
    }

    // ------------------------------------------------------------------ apply

    public LeaveApplication apply(User applicant, LeaveRequest req) {
        LeaveType type = leaveTypes.findById(req.getLeaveTypeId())
                .filter(LeaveType::isActive)
                .orElseThrow(() -> new LeaveException("Unknown leave type."));

        if (req.getToDate().isBefore(req.getFromDate())) {
            throw new LeaveException("'To' date cannot be before 'From' date.");
        }
        if (req.getFromDate().isBefore(LocalDate.now())) {
            throw new LeaveException("Leave cannot start in the past.");
        }
        if (req.getSuperiorEmail().trim().equalsIgnoreCase(applicant.getEmail())) {
            throw new LeaveException("The superior's e-mail cannot be your own.");
        }
        if (applications.countOverlapping(applicant, req.getFromDate(), req.getToDate()) > 0) {
            throw new LeaveException("You already have a pending or approved leave in these dates.");
        }

        BigDecimal days = holidayService.workingDays(req.getFromDate(), req.getToDate());
        if (days.signum() == 0) {
            throw new LeaveException("The chosen dates are all weekends or public holidays.");
        }
        BigDecimal available = available(applicant, type);
        if (days.compareTo(available) > 0) {
            throw new LeaveException("Not enough " + type.getName() + " balance: you asked for "
                    + days.stripTrailingZeros().toPlainString() + " day(s) but only "
                    + available.stripTrailingZeros().toPlainString() + " are available.");
        }

        LeaveApplication a = new LeaveApplication();
        a.setApplicant(applicant);
        a.setLeaveType(type);
        a.setFromDate(req.getFromDate());
        a.setToDate(req.getToDate());
        a.setDays(days);
        a.setReason(req.getReason().trim());
        a.setContactAddress(req.getContactAddress());
        a.setSuperiorEmail(req.getSuperiorEmail().trim().toLowerCase());
        applications.save(a);

        notify(a, "Leave applied",
                applicant.getFullName() + " has applied for leave and it is waiting for approval.");
        return a;
    }

    /** Balance minus days already requested in pending applications. */
    @Transactional(readOnly = true)
    public BigDecimal available(User user, LeaveType type) {
        BigDecimal balance = balances.findByUserAndLeaveType(user, type)
                .map(LeaveBalance::getBalance).orElse(BigDecimal.ZERO);
        return balance.subtract(applications.sumPendingDays(user, type));
    }

    // --------------------------------------------------------------- withdraw

    public void withdraw(User applicant, Long applicationId) {
        LeaveApplication a = get(applicationId);
        if (!a.getApplicant().getId().equals(applicant.getId())) {
            throw new LeaveException("You can only withdraw your own applications.");
        }
        if (a.getStatus() != LeaveStatus.PENDING) {
            throw new LeaveException("Only applications that are not yet approved can be withdrawn.");
        }
        a.setStatus(LeaveStatus.WITHDRAWN);
        a.setDecidedAt(LocalDateTime.now());
        notify(a, "Leave withdrawn", applicant.getFullName() + " has withdrawn this leave application.");
    }

    // -------------------------------------------------------- approve / reject

    public void approve(User approver, Long applicationId, String comment) {
        LeaveApplication a = pendingForDecision(approver, applicationId);
        LeaveBalance balance = balances.findByUserAndLeaveType(a.getApplicant(), a.getLeaveType())
                .orElseThrow(() -> new LeaveException("The applicant has no balance for this leave type."));
        if (balance.getBalance().compareTo(a.getDays()) < 0) {
            throw new LeaveException("The applicant no longer has enough balance for this leave.");
        }
        balance.setBalance(balance.getBalance().subtract(a.getDays()));
        decide(a, LeaveStatus.APPROVED, approver, comment);
        notify(a, "Leave approved", "This leave has been APPROVED by " + approver.getFullName() + ".");
    }

    public void reject(User approver, Long applicationId, String comment) {
        LeaveApplication a = pendingForDecision(approver, applicationId);
        if (comment == null || comment.isBlank()) {
            throw new LeaveException("Please give a reason for rejecting.");
        }
        decide(a, LeaveStatus.REJECTED, approver, comment);
        notify(a, "Leave rejected", "This leave has been REJECTED by " + approver.getFullName() + ".");
    }

    /**
     * Auto-approval: pending applications older than {@code days} days are approved
     * by the system if the balance allows. Called by the scheduler.
     */
    public int autoApprove(int days) {
        int count = 0;
        for (LeaveApplication a : applications.findByStatusAndAppliedAtBefore(
                LeaveStatus.PENDING, LocalDateTime.now().minusDays(days))) {
            LeaveBalance balance = balances.findByUserAndLeaveType(a.getApplicant(), a.getLeaveType()).orElse(null);
            if (balance == null || balance.getBalance().compareTo(a.getDays()) < 0) {
                continue;
            }
            balance.setBalance(balance.getBalance().subtract(a.getDays()));
            decide(a, LeaveStatus.APPROVED, null,
                    "Automatically approved: no decision within " + days + " day(s).");
            notify(a, "Leave auto-approved",
                    "No decision was taken within " + days + " day(s), so this leave was approved automatically.");
            count++;
        }
        return count;
    }

    /** Can this user decide on this application? Manager of the applicant, the named superior, or an admin. */
    @Transactional(readOnly = true)
    public boolean canDecide(User user, LeaveApplication a) {
        if (a.getApplicant().getId().equals(user.getId())) {
            return false;
        }
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() != Role.MANAGER) {
            return false;
        }
        User manager = a.getApplicant().getManager();
        return (manager != null && manager.getId().equals(user.getId()))
                || a.getSuperiorEmail().equalsIgnoreCase(user.getEmail());
    }

    // ---------------------------------------------------------------- queries

    @Transactional(readOnly = true)
    public LeaveApplication get(Long id) {
        return applications.findById(id).orElseThrow(() -> new LeaveException("Application not found."));
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> history(User user) {
        return applications.findByApplicantOrderByAppliedAtDesc(user);
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> pendingFor(User approver) {
        return approver.getRole() == Role.ADMIN
                ? applications.findByStatusOrderByAppliedAtAsc(LeaveStatus.PENDING).stream()
                    .filter(a -> !a.getApplicant().getId().equals(approver.getId())).toList()
                : applications.findPendingFor(approver);
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> teamHistory(User approver) {
        return approver.getRole() == Role.ADMIN
                ? applications.findAll(org.springframework.data.domain.Sort.by("appliedAt").descending())
                : applications.findAllFor(approver);
    }

    @Transactional(readOnly = true)
    public List<LeaveApplication> onLeaveToday() {
        return applications.findOnLeaveOn(LocalDate.now());
    }

    // ---------------------------------------------------------------- helpers

    private LeaveApplication pendingForDecision(User approver, Long id) {
        LeaveApplication a = get(id);
        if (!canDecide(approver, a)) {
            throw new LeaveException("You are not allowed to decide on this application.");
        }
        if (a.getStatus() != LeaveStatus.PENDING) {
            throw new LeaveException("This application is already " + a.getStatus().name().toLowerCase() + ".");
        }
        return a;
    }

    private void decide(LeaveApplication a, LeaveStatus status, User by, String comment) {
        a.setStatus(status);
        a.setDecidedBy(by);
        a.setDecidedAt(LocalDateTime.now());
        a.setDecisionComment(comment == null || comment.isBlank() ? null : comment.trim());
    }

    /** E-mails the applicant, the superior named on the form and the applicant's manager. */
    private void notify(LeaveApplication a, String subjectPrefix, String headline) {
        User applicant = a.getApplicant();
        List<String> to = new ArrayList<>();
        to.add(applicant.getEmail());
        to.add(a.getSuperiorEmail());
        if (applicant.getManager() != null) {
            to.add(applicant.getManager().getEmail());
        }
        String body = headline + "\n\n"
                + "Employee : " + applicant.getFullName() + " <" + applicant.getEmail() + ">\n"
                + "Type     : " + a.getLeaveType().getName() + "\n"
                + "Dates    : " + DATE.format(a.getFromDate()) + " to " + DATE.format(a.getToDate())
                + " (" + a.getDays().stripTrailingZeros().toPlainString() + " working day(s))\n"
                + "Reason   : " + a.getReason() + "\n"
                + (a.getContactAddress() == null || a.getContactAddress().isBlank() ? ""
                    : "Contact  : " + a.getContactAddress() + "\n")
                + "Status   : " + a.getStatus() + "\n"
                + (a.getDecisionComment() == null ? "" : "Comment  : " + a.getDecisionComment() + "\n")
                + "\n-- Leave Scheduler";
        notifications.send(to, "[Leave Scheduler] " + subjectPrefix + ": " + applicant.getFullName()
                + ", " + DATE.format(a.getFromDate()), body);
    }
}
