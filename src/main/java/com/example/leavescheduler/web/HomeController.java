package com.example.leavescheduler.web;

import com.example.leavescheduler.model.LeaveBalance;
import com.example.leavescheduler.model.Role;
import com.example.leavescheduler.model.User;
import com.example.leavescheduler.security.CurrentUser;
import com.example.leavescheduler.service.HolidayService;
import com.example.leavescheduler.service.LeaveService;
import com.example.leavescheduler.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
public class HomeController {

    private final CurrentUser currentUser;
    private final LeaveService leaveService;
    private final UserService userService;
    private final HolidayService holidayService;

    public HomeController(CurrentUser currentUser, LeaveService leaveService, UserService userService,
                          HolidayService holidayService) {
        this.currentUser = currentUser;
        this.leaveService = leaveService;
        this.userService = userService;
        this.holidayService = holidayService;
    }

    @GetMapping("/")
    public String dashboard(Model model) {
        User me = currentUser.get();
        Map<LeaveBalance, BigDecimal> balances = new LinkedHashMap<>();
        for (LeaveBalance b : userService.balancesOf(me)) {
            balances.put(b, leaveService.available(me, b.getLeaveType()));
        }
        model.addAttribute("me", me);
        model.addAttribute("balances", balances);
        model.addAttribute("recent", leaveService.history(me).stream().limit(5).toList());
        model.addAttribute("holidays", holidayService.upcoming(5));
        if (me.getRole() != Role.EMPLOYEE) {
            model.addAttribute("pendingCount", leaveService.pendingFor(me).size());
            model.addAttribute("onLeave", leaveService.onLeaveToday());
        }
        return "dashboard";
    }
}
