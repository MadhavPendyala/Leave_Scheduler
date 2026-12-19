package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.Holiday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository extends JpaRepository<Holiday, Long> {
    List<Holiday> findByDateBetweenOrderByDate(LocalDate from, LocalDate to);
    List<Holiday> findAllByOrderByDate();
    boolean existsByDate(LocalDate date);
}
