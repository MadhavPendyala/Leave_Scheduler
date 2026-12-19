package com.example.leavescheduler.service;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

/** Form data for a new leave application. */
public class LeaveRequest {

    @NotNull(message = "Choose a leave type")
    private Long leaveTypeId;

    @NotNull(message = "From date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @NotNull(message = "To date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    @NotBlank(message = "Reason is required")
    @Size(max = 500)
    private String reason;

    @Size(max = 300)
    private String contactAddress;

    @NotBlank(message = "Superior's e-mail is required")
    @Email(message = "Enter a valid e-mail")
    private String superiorEmail;

    public Long getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(Long leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getContactAddress() { return contactAddress; }
    public void setContactAddress(String contactAddress) { this.contactAddress = contactAddress; }
    public String getSuperiorEmail() { return superiorEmail; }
    public void setSuperiorEmail(String superiorEmail) { this.superiorEmail = superiorEmail; }
}
