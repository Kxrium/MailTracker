package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.CustodyTransferService;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequiredArgsConstructor
@RequestMapping("/custody")
public class CustodyController {

    private final CustodyTransferService custodyTransferService;
    private final DeliveryItemService deliveryItemService;
    private final UserService userService;

    @GetMapping
    public String showCustodyForm(Model model, Authentication authentication) {

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        // Registered delivery items
        model.addAttribute(
                "items",
                deliveryItemService.getItemsByStatus(
                        DeliveryItem.DeliveryStatus.REGISTERED
                )
        );

        // Active courier accounts
        model.addAttribute(
                "couriers",
                userService.getAllUsers().stream()
                        .filter(u -> u.getRole() == User.Role.COURIER)
                        .filter(u -> u.getStatus() == User.UserStatus.ACTIVE)
                        .toList()
        );

        // Logged in user
        model.addAttribute("currentUser", currentUser);

        return "custody";
    }

    @PostMapping
    public String logTransfer(
            @RequestParam List<String> deliveryIds,
            @RequestParam String courierName,
            @RequestParam String courierContact,
            @RequestParam(required = false) Long courierUserId,
            @RequestParam(required = false) String driverName,
            @RequestParam(required = false) String driverId,
            @RequestParam(required = false) String notes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {

            User transferredBy = userService
                    .findByEmail(authentication.getName())
                    .orElseThrow(() ->
                            new RuntimeException("User not found"));

            User courierUser = null;

            // Linked courier account
            if (courierUserId != null) {
                courierUser = userService.getUserById(courierUserId);
            }

            String fullCourierName = courierName;

            // Internal / custom driver handling
            if ("Other".equals(courierName)
                    && driverName != null
                    && !driverName.isBlank()) {

                fullCourierName =
                        driverName + " (ID: " + driverId + ")";
            }

            // Process all selected items
            for (String deliveryId : deliveryIds) {

                custodyTransferService.logTransfer(
                        deliveryId,
                        transferredBy,
                        fullCourierName,
                        courierUser,
                        courierContact,
                        driverName,
                        notes
                );
            }

            redirectAttributes.addFlashAttribute(
                    "success",
                    deliveryIds.size()
                            + " item(s) transferred to "
                            + fullCourierName
                            + " successfully!"
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );
        }

        return "redirect:/custody";
    }
}