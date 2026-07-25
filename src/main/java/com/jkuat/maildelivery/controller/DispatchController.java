package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/dispatch")
public class DispatchController {

    private final DeliveryItemService deliveryItemService;
    private final UserService userService;

    @GetMapping
    public String showDispatchForm(Model model, Authentication authentication) {
        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        model.addAttribute("recipients",
            userService.getAllUsers().stream()
                .filter(u -> u.getRole() == User.Role.RECIPIENT)
                .filter(u -> u.getStatus() == User.UserStatus.ACTIVE)
                .filter(u -> u.getCreatedAt() != null && u.getCreatedAt().isAfter(java.time.LocalDateTime.now().minusHours(24)))
                .toList());
        model.addAttribute("priorities", DeliveryItem.Priority.values());
        model.addAttribute("currentUser", currentUser);
        return "dispatch";
    }

    @PostMapping
    public String registerItem(
            @RequestParam String senderName,
            @RequestParam String senderPhone,
            @RequestParam(required = false) String senderEmail,  // ADDED
            @RequestParam Long recipientId,
            @RequestParam String destination,
            @RequestParam DeliveryItem.Priority priority,
            @RequestParam(required = false) String description,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User registeredBy = userService
                    .findByEmail(authentication.getName())
                    .orElseThrow(() ->
                        new RuntimeException("User not found"));
            User recipient = userService.getUserById(recipientId);

            DeliveryItem item = deliveryItemService.registerItem(
                    senderName, senderPhone, senderEmail,  // ADDED
                    recipient, registeredBy, destination,
                    priority, description);

            redirectAttributes.addFlashAttribute("success",
                    "Item registered successfully! Delivery ID: "
                    + item.getDeliveryId());
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/dispatch";
    }
}