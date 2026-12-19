package com.example.leavescheduler.web;

import com.example.leavescheduler.model.User;
import com.example.leavescheduler.security.CurrentUser;
import com.example.leavescheduler.service.LeaveService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/approvals")
public class ApprovalController {

    private final CurrentUser currentUser;
    private final LeaveService leaveService;

    public ApprovalController(CurrentUser currentUser, LeaveService leaveService) {
        this.currentUser = currentUser;
        this.leaveService = leaveService;
    }

    @GetMapping
    public String list(Model model) {
        User me = currentUser.get();
        model.addAttribute("pending", leaveService.pendingFor(me));
        model.addAttribute("team", leaveService.teamHistory(me).stream().limit(50).toList());
        return "manager/approvals";
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable Long id, @RequestParam(required = false) String comment,
                          RedirectAttributes flash) {
        leaveService.approve(currentUser.get(), id, comment);
        flash.addFlashAttribute("message", "Leave approved. The employee has been notified.");
        return "redirect:/approvals";
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String comment,
                         RedirectAttributes flash) {
        leaveService.reject(currentUser.get(), id, comment);
        flash.addFlashAttribute("message", "Leave rejected. The employee has been notified.");
        return "redirect:/approvals";
    }
}
