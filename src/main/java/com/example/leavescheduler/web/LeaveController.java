package com.example.leavescheduler.web;

import com.example.leavescheduler.model.LeaveApplication;
import com.example.leavescheduler.model.User;
import com.example.leavescheduler.security.CurrentUser;
import com.example.leavescheduler.service.*;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/leave")
public class LeaveController {

    private final CurrentUser currentUser;
    private final LeaveService leaveService;
    private final LeaveTypeService leaveTypeService;

    public LeaveController(CurrentUser currentUser, LeaveService leaveService, LeaveTypeService leaveTypeService) {
        this.currentUser = currentUser;
        this.leaveService = leaveService;
        this.leaveTypeService = leaveTypeService;
    }

    @GetMapping("/apply")
    public String applyForm(Model model) {
        User me = currentUser.get();
        LeaveRequest req = new LeaveRequest();
        if (me.getManager() != null) {
            req.setSuperiorEmail(me.getManager().getEmail());
        }
        model.addAttribute("req", req);
        model.addAttribute("types", leaveTypeService.active());
        return "employee/apply";
    }

    @PostMapping("/apply")
    public String apply(@Valid @ModelAttribute("req") LeaveRequest req, BindingResult result,
                        Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                LeaveApplication a = leaveService.apply(currentUser.get(), req);
                flash.addFlashAttribute("message", "Leave applied for " + a.getDays().stripTrailingZeros().toPlainString()
                        + " working day(s). Your superior has been notified.");
                return "redirect:/leave/history";
            } catch (LeaveException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        model.addAttribute("types", leaveTypeService.active());
        return "employee/apply";
    }

    @GetMapping("/history")
    public String history(Model model) {
        model.addAttribute("applications", leaveService.history(currentUser.get()));
        return "employee/history";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        User me = currentUser.get();
        LeaveApplication a = leaveService.get(id);
        boolean mine = a.getApplicant().getId().equals(me.getId());
        boolean canDecide = leaveService.canDecide(me, a);
        if (!mine && !canDecide) {
            throw new LeaveException("You cannot view this application.");
        }
        model.addAttribute("a", a);
        model.addAttribute("mine", mine);
        model.addAttribute("canDecide", canDecide);
        return "employee/detail";
    }

    @PostMapping("/{id}/withdraw")
    public String withdraw(@PathVariable Long id, RedirectAttributes flash) {
        leaveService.withdraw(currentUser.get(), id);
        flash.addFlashAttribute("message", "Application withdrawn.");
        return "redirect:/leave/history";
    }
}
