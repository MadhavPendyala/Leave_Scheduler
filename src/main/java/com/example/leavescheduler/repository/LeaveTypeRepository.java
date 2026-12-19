package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, Long> {
    List<LeaveType> findByActiveTrueOrderByName();
    boolean existsByNameIgnoreCase(String name);
}
