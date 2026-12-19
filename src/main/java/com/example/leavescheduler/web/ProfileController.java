package com.example.leavescheduler.web;

import com.example.leavescheduler.security.CurrentUser;
import com.example.leavescheduler.service.LeaveException;
import com.example.leavescheduler.service.UserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {

    private final CurrentUser currentUser;
    private final UserService userService;

    public ProfileController(CurrentUser currentUser, UserService userService) {
        this.currentUser = currentUser;
        this.userService = userService;
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        model.addAttribute("me", currentUser.get());
        return "profile";
    }

    @PostMapping("/profile/password")
    public String changePassword(@RequestParam String currentPassword, @RequestParam String newPassword,
                                 @RequestParam String confirmPassword, Model model, RedirectAttributes flash) {
        try {
            userService.changePassword(currentUser.get(), currentPassword, newPassword, confirmPassword);
            flash.addFlashAttribute("message", "Password changed.");
            return "redirect:/profile";
        } catch (LeaveException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("me", currentUser.get());
            return "profile";
        }
    }
}
