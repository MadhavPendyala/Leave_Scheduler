package com.example.leavescheduler.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One periodic credit given to one user. The (user, type, period) key stops the
 * same month from being credited twice, even if the job is run again by hand.
 */
@Entity
@Table(name = "leave_credits",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "leave_type_id", "period"}))
public class LeaveCredit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "leave_type_id")
    private LeaveType leaveType;

    /** Month credited, e.g. "2026-12". */
    @Column(nullable = false, length = 7)
    private String period;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal days;

    @Column(nullable = false)
    private LocalDateTime creditedAt = LocalDateTime.now();

    public LeaveCredit() {}

    public LeaveCredit(User user, LeaveType leaveType, String period, BigDecimal days) {
        this.user = user;
        this.leaveType = leaveType;
        this.period = period;
        this.days = days;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public LeaveType getLeaveType() { return leaveType; }
    public String getPeriod() { return period; }
    public BigDecimal getDays() { return days; }
    public LocalDateTime getCreditedAt() { return creditedAt; }
}
