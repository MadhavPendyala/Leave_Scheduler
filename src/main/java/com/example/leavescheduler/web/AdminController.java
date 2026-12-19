package com.example.leavescheduler.web;

import com.example.leavescheduler.model.Role;
import com.example.leavescheduler.model.User;
import com.example.leavescheduler.service.*;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.YearMonth;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final LeaveTypeService leaveTypeService;
    private final CreditService creditService;

    public AdminController(UserService userService, LeaveTypeService leaveTypeService, CreditService creditService) {
        this.userService = userService;
        this.leaveTypeService = leaveTypeService;
        this.creditService = creditService;
    }

    // ------------------------------------------------------------------ users

    @GetMapping("/users")
    public String users(Model model) {
        model.addAttribute("users", userService.all());
        return "admin/users";
    }

    @GetMapping("/users/new")
    public String newUser(Model model) {
        return userForm(new UserForm(), null, model);
    }

    @GetMapping("/users/{id}")
    public String editUser(@PathVariable Long id, Model model) {
        User u = userService.getUser(id);
        UserForm f = new UserForm();
        f.setId(u.getId());
        f.setFullName(u.getFullName());
        f.setEmail(u.getEmail());
        f.setDepartment(u.getDepartment());
        f.setRole(u.getRole());
        f.setActive(u.isActive());
        f.setManagerId(u.getManager() == null ? null : u.getManager().getId());
        return userForm(f, u, model);
    }

    @PostMapping("/users")
    public String saveUser(@Valid @ModelAttribute("form") UserForm form, BindingResult result,
                           Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                User u = userService.save(form);
                flash.addFlashAttribute("message", "Saved " + u.getFullName() + ".");
                return "redirect:/admin/users/" + u.getId();
            } catch (LeaveException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        return userForm(form, form.getId() == null ? null : userService.getUser(form.getId()), model);
    }

    @PostMapping("/users/{id}/balance")
    public String setBalance(@PathVariable Long id, @RequestParam Long leaveTypeId,
                             @RequestParam BigDecimal balance, RedirectAttributes flash) {
        userService.setBalance(id, leaveTypeId, balance);
        flash.addFlashAttribute("message", "Balance updated.");
        return "redirect:/admin/users/" + id;
    }

    private String userForm(UserForm form, User existing, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("roles", Role.values());
        model.addAttribute("approvers", userService.approvers());
        model.addAttribute("balances", existing == null ? java.util.List.of() : userService.balancesOf(existing));
        return "admin/user-form";
    }

    // ------------------------------------------------------------ leave types

    @GetMapping("/leave-types")
    public String leaveTypes(Model model) {
        model.addAttribute("types", leaveTypeService.all());
        return "admin/leave-types";
    }

    @PostMapping("/leave-types")
    public String saveLeaveType(@RequestParam(required = false) Long id, @RequestParam String name,
                                @RequestParam BigDecimal monthlyCredit, @RequestParam BigDecimal maxBalance,
                                @RequestParam(defaultValue = "false") boolean active, RedirectAttributes flash) {
        leaveTypeService.save(id, name, monthlyCredit, maxBalance, active);
        flash.addFlashAttribute("message", "Leave type saved.");
        return "redirect:/admin/leave-types";
    }

    // ---------------------------------------------------------------- credits

    @PostMapping("/credit-now")
    public String creditNow(RedirectAttributes flash) {
        int n = creditService.creditMonth(YearMonth.now());
        flash.addFlashAttribute("message", n == 0
                ? "Everyone has already been credited for " + YearMonth.now() + "."
                : "Credited leave for " + YearMonth.now() + " to " + n + " user(s).");
        return "redirect:/admin/leave-types";
    }
}
