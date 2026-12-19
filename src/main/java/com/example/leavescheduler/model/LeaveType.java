package com.example.leavescheduler.model;

import jakarta.persistence.*;
import java.math.BigDecimal;

/**
 * A kind of leave (Casual, Sick, Earned...) and its crediting policy.
 * Every month each active user is credited {@code monthlyCredit} days,
 * never going above {@code maxBalance}.
 */
@Entity
@Table(name = "leave_types")
public class LeaveType {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal monthlyCredit = BigDecimal.ONE;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal maxBalance = BigDecimal.valueOf(30);

    private boolean active = true;

    public LeaveType() {}

    public LeaveType(String name, BigDecimal monthlyCredit, BigDecimal maxBalance) {
        this.name = name;
        this.monthlyCredit = monthlyCredit;
        this.maxBalance = maxBalance;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public BigDecimal getMonthlyCredit() { return monthlyCredit; }
    public void setMonthlyCredit(BigDecimal monthlyCredit) { this.monthlyCredit = monthlyCredit; }
    public BigDecimal getMaxBalance() { return maxBalance; }
    public void setMaxBalance(BigDecimal maxBalance) { this.maxBalance = maxBalance; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
