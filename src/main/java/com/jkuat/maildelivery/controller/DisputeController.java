package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.DisputeService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
@RequestMapping("/disputes")
public class DisputeController {

    private final DisputeService disputeService;
    private final DeliveryItemService deliveryItemService;
    private final UserService userService;

    @GetMapping
    public String showDisputesPage(Model model, Authentication authentication) {
        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));
        model.addAttribute("openDisputes", disputeService.getOpenDisputes());
        model.addAttribute("items", deliveryItemService.getAllItems());
        model.addAttribute("currentUser", currentUser);
        return "disputes";
    }

    @PostMapping("/flag")
    public String flagDispute(
            @RequestParam String deliveryId,
            @RequestParam String description,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User raisedBy = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            disputeService.flagDispute(deliveryId, raisedBy, description);
            redirectAttributes.addFlashAttribute("success",
                    "Dispute flagged successfully for " + deliveryId);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/disputes";
    }

    @PostMapping("/resolve/{disputeId}")
    public String resolveDispute(
            @PathVariable Long disputeId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User resolvedBy = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            disputeService.resolveDispute(disputeId, resolvedBy);
            redirectAttributes.addFlashAttribute("success",
                    "Dispute resolved successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/disputes";
    }
}