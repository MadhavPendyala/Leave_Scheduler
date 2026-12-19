package com.example.leavescheduler.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

@Component
public class ScheduledJobs {

    private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);

    private final CreditService creditService;
    private final LeaveService leaveService;
    private final int autoApproveDays;
    private final boolean creditOnStartup;

    public ScheduledJobs(CreditService creditService, LeaveService leaveService,
                         @Value("${app.leave.auto-approve-after-days:0}") int autoApproveDays,
                         @Value("${app.leave.credit-on-startup:true}") boolean creditOnStartup) {
        this.creditService = creditService;
        this.leaveService = leaveService;
        this.autoApproveDays = autoApproveDays;
        this.creditOnStartup = creditOnStartup;
    }

    /** Catch up if the server was down on the 1st: the current month is credited only once anyway. */
    @EventListener(ApplicationReadyEvent.class)
    public void creditOnStartup() {
        if (creditOnStartup) {
            creditService.creditMonth(YearMonth.now());
        }
    }

    /** Default: 00:05 on the 1st of every month. Safe to run more than once. */
    @Scheduled(cron = "${app.leave.credit-cron:0 5 0 1 * *}")
    public void monthlyCredit() {
        creditService.creditMonth(YearMonth.now());
    }

    /** Default: every hour. Does nothing when auto-approval is switched off (0). */
    @Scheduled(cron = "${app.leave.auto-approve-cron:0 0 * * * *}")
    public void autoApprove() {
        if (autoApproveDays > 0) {
            int n = leaveService.autoApprove(autoApproveDays);
            if (n > 0) {
                log.info("Auto-approved {} leave application(s)", n);
            }
        }
    }
}
