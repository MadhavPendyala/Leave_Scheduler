package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.LeaveCredit;
import com.example.leavescheduler.model.LeaveType;
import com.example.leavescheduler.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveCreditRepository extends JpaRepository<LeaveCredit, Long> {
    boolean existsByUserAndLeaveTypeAndPeriod(User user, LeaveType leaveType, String period);
    List<LeaveCredit> findByUserOrderByCreditedAtDesc(User user);
}
