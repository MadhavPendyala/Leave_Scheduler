package com.example.leavescheduler.repository;

import com.example.leavescheduler.model.LeaveApplication;
import com.example.leavescheduler.model.LeaveStatus;
import com.example.leavescheduler.model.LeaveType;
import com.example.leavescheduler.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface LeaveApplicationRepository extends JpaRepository<LeaveApplication, Long> {

    List<LeaveApplication> findByApplicantOrderByAppliedAtDesc(User applicant);

    List<LeaveApplication> findByStatusOrderByAppliedAtAsc(LeaveStatus status);

    List<LeaveApplication> findByStatusAndAppliedAtBefore(LeaveStatus status, LocalDateTime before);

    /** Pending items a superior must act on: their direct reports, or addressed to their e-mail. */
    @Query("""
           select a from LeaveApplication a
           where a.status = com.example.leavescheduler.model.LeaveStatus.PENDING
             and a.applicant <> :approver
             and (a.applicant.manager = :approver or lower(a.superiorEmail) = lower(:#{#approver.email}))
           order by a.appliedAt asc
           """)
    List<LeaveApplication> findPendingFor(@Param("approver") User approver);

    /** Every application a superior can see (team history). */
    @Query("""
           select a from LeaveApplication a
           where a.applicant <> :approver
             and (a.applicant.manager = :approver or lower(a.superiorEmail) = lower(:#{#approver.email}))
           order by a.appliedAt desc
           """)
    List<LeaveApplication> findAllFor(@Param("approver") User approver);

    @Query("""
           select coalesce(sum(a.days), 0) from LeaveApplication a
           where a.applicant = :user and a.leaveType = :type
             and a.status = com.example.leavescheduler.model.LeaveStatus.PENDING
           """)
    BigDecimal sumPendingDays(@Param("user") User user, @Param("type") LeaveType type);

    /** Active (pending or approved) applications of a user that overlap the given range. */
    @Query("""
           select count(a) from LeaveApplication a
           where a.applicant = :user
             and a.status in (com.example.leavescheduler.model.LeaveStatus.PENDING,
                              com.example.leavescheduler.model.LeaveStatus.APPROVED)
             and a.fromDate <= :to and a.toDate >= :from
           """)
    long countOverlapping(@Param("user") User user, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Applications whose leave falls (at least partly) inside a date range, for reports. */
    @Query("""
           select a from LeaveApplication a
           where a.fromDate <= :to and a.toDate >= :from
           order by a.applicant.fullName, a.fromDate
           """)
    List<LeaveApplication> findInRange(@Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Approved leave of everyone on a given day: who is out today. */
    @Query("""
           select a from LeaveApplication a
           where a.status = com.example.leavescheduler.model.LeaveStatus.APPROVED
             and a.fromDate <= :day and a.toDate >= :day
           order by a.applicant.fullName
           """)
    List<LeaveApplication> findOnLeaveOn(@Param("day") LocalDate day);
}
