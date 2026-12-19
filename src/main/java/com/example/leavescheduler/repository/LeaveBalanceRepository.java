package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.LeaveBalance;
import com.example.leavescheduler.model.LeaveType;
import com.example.leavescheduler.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {
    Optional<LeaveBalance> findByUserAndLeaveType(User user, LeaveType leaveType);
    List<LeaveBalance> findByUserOrderByLeaveTypeName(User user);
}
