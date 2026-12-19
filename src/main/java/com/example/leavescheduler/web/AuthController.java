package com.example.leavescheduler.web;

import com.example.leavescheduler.service.LeaveException;
import com.example.leavescheduler.service.RegistrationForm;
import com.example.leavescheduler.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegistrationForm());
        model.addAttribute("approvers", userService.approvers());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult result,
                           Model model, RedirectAttributes flash) {
        if (!result.hasErrors()) {
            try {
                userService.register(form);
                flash.addFlashAttribute("message", "Account created. You can log in now.");
                return "redirect:/login";
            } catch (LeaveException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        model.addAttribute("approvers", userService.approvers());
        return "register";
    }
}
