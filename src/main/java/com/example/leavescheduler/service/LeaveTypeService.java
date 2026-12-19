package com.example.leavescheduler.service;

import com.example.leavescheduler.model.LeaveType;
import com.example.leavescheduler.model.User;
import com.example.leavescheduler.repository.LeaveTypeRepository;
import com.example.leavescheduler.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@Transactional
public class LeaveTypeService {

    private final LeaveTypeRepository leaveTypes;
    private final UserRepository users;
    private final UserService userService;

    public LeaveTypeService(LeaveTypeRepository leaveTypes, UserRepository users, UserService userService) {
        this.leaveTypes = leaveTypes;
        this.users = users;
        this.userService = userService;
    }

    @Transactional(readOnly = true)
    public List<LeaveType> all() {
        return leaveTypes.findAll(org.springframework.data.domain.Sort.by("name"));
    }

    @Transactional(readOnly = true)
    public List<LeaveType> active() {
        return leaveTypes.findByActiveTrueOrderByName();
    }

    public void save(Long id, String name, BigDecimal monthlyCredit, BigDecimal maxBalance, boolean active) {
        if (name == null || name.isBlank() || monthlyCredit == null || maxBalance == null
                || monthlyCredit.signum() < 0 || maxBalance.signum() < 0) {
            throw new LeaveException("Name, monthly credit and maximum balance are required and cannot be negative.");
        }
        LeaveType t;
        if (id == null) {
            if (leaveTypes.existsByNameIgnoreCase(name.trim())) {
                throw new LeaveException("A leave type with this name already exists.");
            }
            t = new LeaveType();
        } else {
            t = leaveTypes.findById(id).orElseThrow(() -> new LeaveException("Unknown leave type."));
        }
        t.setName(name.trim());
        t.setMonthlyCredit(monthlyCredit);
        t.setMaxBalance(maxBalance);
        t.setActive(active);
        leaveTypes.save(t);
        if (active) {
            for (User u : users.findByActiveTrue()) {
                userService.ensureBalances(u);
            }
        }
    }
}
