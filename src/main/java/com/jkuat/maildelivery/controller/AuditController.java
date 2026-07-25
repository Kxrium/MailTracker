package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.AuditLog;
import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import com.jkuat.maildelivery.service.AuditLogService;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@RequestMapping("/audit")
public class AuditController {

    private final AuditLogService auditLogService;
    private final DeliveryItemService deliveryItemService;
    private final CustodyTransferRepository custodyTransferRepository;
    private final UserService userService;

    @GetMapping
    public String showAuditPage(Model model, Authentication authentication) {
        List<DeliveryItem> items = deliveryItemService.getAllItems();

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
        model.addAttribute("currentUser", currentUser);
        return "audit";
    }

    @GetMapping("/{deliveryId}")
    public String viewAuditTrail(@PathVariable String deliveryId,
            Model model, Authentication authentication) {

        List<DeliveryItem> items = deliveryItemService.getAllItems();

        List<String> destinations = items.stream()
                .map(DeliveryItem::getDestination)
                .distinct().sorted().toList();

        Map<String, String> itemCourierMap = new HashMap<>();
        List<CustodyTransfer> transfers2 = custodyTransferRepository.findAll();
        transfers2.forEach(transfer -> {
            itemCourierMap.put(
                transfer.getDeliveryItem().getDeliveryId(),
                transfer.getCourierName());
        });

        List<String> couriers = transfers2
                .stream().map(CustodyTransfer::getCourierName)
                .distinct().sorted().toList();

        DeliveryItem item = deliveryItemService.getById(deliveryId);
        List<AuditLog> logs = auditLogService.getAuditTrail(item);

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("items", items);
        model.addAttribute("destinations", destinations);
        model.addAttribute("couriers", couriers);
        model.addAttribute("itemCourierMap", itemCourierMap);
        model.addAttribute("item", item);
        model.addAttribute("logs", logs);
        model.addAttribute("currentUser", currentUser);
        return "audit";
    }
}