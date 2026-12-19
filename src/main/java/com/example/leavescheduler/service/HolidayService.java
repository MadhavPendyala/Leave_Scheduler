package com.example.leavescheduler.service;

import com.example.leavescheduler.model.Holiday;
import com.example.leavescheduler.repository.HolidayRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class HolidayService {

    private final HolidayRepository holidays;

    public HolidayService(HolidayRepository holidays) {
        this.holidays = holidays;
    }

    /**
     * Number of leave days charged for a date range: every day from {@code from} to
     * {@code to} inclusive, except Saturdays, Sundays and public holidays.
     */
    public BigDecimal workingDays(LocalDate from, LocalDate to) {
        Set<LocalDate> off = holidays.findByDateBetweenOrderByDate(from, to).stream()
                .map(Holiday::getDate).collect(Collectors.toSet());
        long count = from.datesUntil(to.plusDays(1))
                .filter(d -> d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY)
                .filter(d -> !off.contains(d))
                .count();
        return BigDecimal.valueOf(count);
    }

    public List<Holiday> forYear(int year) {
        return holidays.findByDateBetweenOrderByDate(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
    }

    public List<Holiday> upcoming(int limit) {
        LocalDate today = LocalDate.now();
        return holidays.findByDateBetweenOrderByDate(today, today.plusYears(1)).stream().limit(limit).toList();
    }

    @Transactional
    public Holiday add(LocalDate date, String name) {
        if (date == null || name == null || name.isBlank()) {
            throw new LeaveException("Date and name are required.");
        }
        if (holidays.existsByDate(date)) {
            throw new LeaveException("There is already a holiday on " + date + ".");
        }
        return holidays.save(new Holiday(date, name.trim()));
    }

    @Transactional
    public void delete(Long id) {
        holidays.deleteById(id);
    }
}
