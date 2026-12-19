package com.example.leavescheduler.web;

import com.example.leavescheduler.service.HolidayService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class HolidayController {

    private final HolidayService holidayService;

    public HolidayController(HolidayService holidayService) {
        this.holidayService = holidayService;
    }

    @GetMapping("/holidays")
    public String calendar(@RequestParam(required = false) Integer year, Model model) {
        int y = year == null ? LocalDate.now().getYear() : year;
        model.addAttribute("year", y);
        model.addAttribute("holidays", holidayService.forYear(y));
        return "holidays";
    }

    @PostMapping("/admin/holidays")
    public String add(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                      @RequestParam String name, RedirectAttributes flash) {
        holidayService.add(date, name);
        flash.addFlashAttribute("message", "Holiday added.");
        return "redirect:/holidays?year=" + date.getYear();
    }

    @PostMapping("/admin/holidays/{id}/delete")
    public String delete(@PathVariable Long id, @RequestParam int year, RedirectAttributes flash) {
        holidayService.delete(id);
        flash.addFlashAttribute("message", "Holiday removed.");
        return "redirect:/holidays?year=" + year;
    }
}
