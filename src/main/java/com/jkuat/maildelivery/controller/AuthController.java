package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.DisputeService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class AuthController {

    private final DeliveryItemService deliveryItemService;
    private final DisputeService disputeService;
    private final UserService userService;

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/access-denied")
    public String accessDenied(Model model, Authentication authentication) {
        if (authentication != null) {
            userService.findByEmail(authentication.getName())
                    .ifPresent(u -> model.addAttribute("currentUser", u));
        }
        return "access-denied";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication authentication) {
        var allItems = deliveryItemService.getAllItems();
        var inTransit = deliveryItemService
                .getItemsByStatus(DeliveryItem.DeliveryStatus.IN_TRANSIT);
        var delivered = deliveryItemService
                .getItemsByStatus(DeliveryItem.DeliveryStatus.DELIVERED);
        var openDisputes = disputeService.getOpenDisputes();

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("totalItems", allItems.size());
        model.addAttribute("inTransit", inTransit.size());
        model.addAttribute("pendingOtp", delivered.size());
        model.addAttribute("openDisputes", openDisputes.size());
        model.addAttribute("recentItems", allItems.stream().limit(10).toList());
        model.addAttribute("currentUser", currentUser);
        return "dashboard";
    }
}
