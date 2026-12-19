package com.example.leavescheduler.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** How many days of one leave type a user can still take. */
@Entity
@Table(name = "leave_balances",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "leave_type_id"}))
public class LeaveBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "leave_type_id")
    private LeaveType leaveType;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    public LeaveBalance() {}

    public LeaveBalance(User user, LeaveType leaveType, BigDecimal balance) {
        this.user = user;
        this.leaveType = leaveType;
        this.balance = balance;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public LeaveType getLeaveType() { return leaveType; }
    public void setLeaveType(LeaveType leaveType) { this.leaveType = leaveType; }
    public BigDecimal getBalance() { return balance; }
    public void setBalance(BigDecimal balance) { this.balance = balance; }
}
