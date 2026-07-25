package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    @GetMapping
    public String showUsersPage(
            @RequestParam(defaultValue = "false") boolean showAll,
            Model model,
            Authentication authentication) {
        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        var allUsers = userService.getAllUsers();
        var usersToDisplay = showAll ? allUsers : allUsers.stream()
                .filter(u -> u.getStatus() == User.UserStatus.ACTIVE)
                .toList();

        model.addAttribute("users", usersToDisplay);
        model.addAttribute("allUsers", allUsers);
        model.addAttribute("showAll", showAll);
        // Web app roles only — RECIPIENT is not a login role
        model.addAttribute("staffRoles", new User.Role[]{
                User.Role.REGISTRY_STAFF,
                User.Role.RECIPIENT_STAFF,
                User.Role.COURIER
        });
        model.addAttribute("currentUser", currentUser);
        return "users";
    }

    /** Add a REGISTRY_STAFF, RECIPIENT_STAFF, or COURIER account. */
    @PostMapping("/add")
    public String addStaffUser(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String phoneNumber,
            @RequestParam String password,
            @RequestParam User.Role role,
            RedirectAttributes redirectAttributes) {

        try {
            userService.registerUser(fullName, email, phoneNumber, password, role);
            redirectAttributes.addFlashAttribute("success",
                    "User " + fullName + " added successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }

    /** Register a package recipient (addressee) — no password, OTP only. */
    @PostMapping("/add-recipient")
    public String addRecipient(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam String phoneNumber,
            RedirectAttributes redirectAttributes) {

        try {
            userService.registerRecipient(fullName, email, phoneNumber);
            redirectAttributes.addFlashAttribute("success",
                    "Recipient " + fullName + " registered successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/deactivate/{userId}")
    public String deactivateUser(@PathVariable Long userId,
            RedirectAttributes redirectAttributes) {
        try {
            userService.updateUserStatus(userId, User.UserStatus.INACTIVE);
            redirectAttributes.addFlashAttribute("success",
                    "User deactivated/archived successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/delete-recipient/{userId}")
    public String deleteRecipient(@PathVariable Long userId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            User currentUser = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (currentUser.getRole() != User.Role.RECIPIENT_STAFF && currentUser.getRole() != User.Role.REGISTRY_STAFF) {
                throw new RuntimeException("Unauthorized action.");
            }

            userService.updateUserStatus(userId, User.UserStatus.INACTIVE);
            redirectAttributes.addFlashAttribute("success",
                    "Recipient deleted (hidden) successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }

    @PostMapping("/activate/{userId}")
    public String activateUser(@PathVariable Long userId,
            RedirectAttributes redirectAttributes) {
        try {
            userService.updateUserStatus(userId, User.UserStatus.ACTIVE);
            redirectAttributes.addFlashAttribute("success",
                    "User activated successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/users";
    }
}
