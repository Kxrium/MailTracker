package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.PriorityLogService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@RequestMapping("/priority")
public class PriorityController {

    private final DeliveryItemService deliveryItemService;
    private final PriorityLogService priorityLogService;
    private final CustodyTransferRepository custodyTransferRepository;
    private final UserService userService;

    @GetMapping
    public String showPriorityForm(Model model, Authentication authentication) {
        List<DeliveryItem> items = deliveryItemService.getAllItems().stream()
                .filter(i -> i.getCurrentStatus() != DeliveryItem.DeliveryStatus.VERIFIED)
                .toList();

        List<String> destinations = items.stream()
                .map(DeliveryItem::getDestination)
                .distinct().sorted().toList();

        Map<String, String> itemCourierMap = new HashMap<>();
        List<CustodyTransfer> transfers = custodyTransferRepository.findAll();
        transfers.forEach(transfer -> {
            itemCourierMap.put(
                transfer.getDeliveryItem().getDeliveryId(),
                transfer.getCourierName());
        });

        List<String> couriers = transfers
                .stream().map(CustodyTransfer::getCourierName)
                .distinct().sorted().toList();

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("items", items);
        model.addAttribute("destinations", destinations);
        model.addAttribute("couriers", couriers);
        model.addAttribute("itemCourierMap", itemCourierMap);
        model.addAttribute("priorities", DeliveryItem.Priority.values());
        model.addAttribute("currentUser", currentUser);
        return "priority";
    }

    @PostMapping
    public String updatePriority(
            @RequestParam List<String> deliveryIds,
            @RequestParam DeliveryItem.Priority newPriority,
            @RequestParam String reason,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User changedBy = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            int updated = 0;
            for (String deliveryId : deliveryIds) {
                try {
                    priorityLogService.updatePriority(
                            deliveryId, newPriority, changedBy, reason);
                    updated++;
                } catch (Exception e) {
                    // skip items where priority is already the same
                }
            }

            redirectAttributes.addFlashAttribute("success",
                    updated + " item(s) priority updated to "
                    + newPriority + " successfully!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/priority";
    }
}