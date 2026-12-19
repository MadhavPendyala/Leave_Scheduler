package com.example.leavescheduler.web;

import com.example.leavescheduler.model.LeaveApplication;
import com.example.leavescheduler.model.LeaveStatus;
import com.example.leavescheduler.model.User;
import com.example.leavescheduler.security.CurrentUser;
import com.example.leavescheduler.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/reports")
public class ReportController {

    private final CurrentUser currentUser;
    private final ReportService reportService;

    public ReportController(CurrentUser currentUser, ReportService reportService) {
        this.currentUser = currentUser;
        this.reportService = reportService;
    }

    /** Applications in a date range, optionally by status. */
    @GetMapping
    public String applications(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                               @RequestParam(required = false) LeaveStatus status, Model model) {
        LocalDate f = from != null ? from : LocalDate.now().withDayOfMonth(1);
        LocalDate t = to != null ? to : f.plusMonths(1).minusDays(1);
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        model.addAttribute("status", status);
        model.addAttribute("statuses", LeaveStatus.values());
        model.addAttribute("rows", reportService.applications(currentUser.get(), f, t, status));
        return "reports/applications";
    }

    @GetMapping("/csv")
    public ResponseEntity<byte[]> csv(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                      @RequestParam(required = false) LeaveStatus status) {
        List<LeaveApplication> rows = reportService.applications(currentUser.get(), from, to, status);
        byte[] body = ("﻿" + reportService.toCsv(rows)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"leave-" + from + "-to-" + to + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }

    /** Leave taken per employee and type in a year, with current balances. */
    @GetMapping("/summary")
    public String summary(@RequestParam(required = false) Integer year, Model model) {
        User me = currentUser.get();
        int y = year == null ? LocalDate.now().getYear() : year;
        model.addAttribute("year", y);
        model.addAttribute("types", reportService.leaveTypes());
        model.addAttribute("rows", reportService.yearlySummary(me, y));
        return "reports/summary";
    }
}
