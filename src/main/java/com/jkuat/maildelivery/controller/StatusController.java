package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.DeliveryItem.DeliveryStatus;
import com.jkuat.maildelivery.model.DeliveryStatusUpdate;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.model.User.Role;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import com.jkuat.maildelivery.repository.DeliveryStatusUpdateRepository;
import com.jkuat.maildelivery.service.DeliveryItemService;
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
@RequestMapping("/status")
public class StatusController {

    private final DeliveryItemService deliveryItemService;
    private final DeliveryStatusUpdateRepository statusUpdateRepository;
    private final CustodyTransferRepository custodyTransferRepository;
    private final UserService userService;

    @GetMapping
    public String showStatusForm(Model model, Authentication authentication) {

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Role role = currentUser.getRole();

        List<DeliveryItem> items;
        Map<String, String> itemCourierMap = new HashMap<>();

        if (role == Role.COURIER) {

            // Couriers only see items explicitly assigned to them
            items = custodyTransferRepository.findAll().stream()
                    .filter(t -> t.getCourierUser() != null
                            && t.getCourierUser()
                            .getUserId()
                            .equals(currentUser.getUserId()))
                    .map(CustodyTransfer::getDeliveryItem)
                    .filter(i -> i.getCurrentStatus()
                            == DeliveryStatus.IN_TRANSIT)
                    .distinct()
                    .toList();

            model.addAttribute("statuses", new DeliveryStatus[]{
                    DeliveryStatus.IN_TRANSIT,
                    DeliveryStatus.DELIVERY_ATTEMPTED,
                    DeliveryStatus.DELIVERED
            });

        } else if (role == Role.RECIPIENT_STAFF) {

            items = deliveryItemService.getAllItems().stream()
                    .filter(i ->
                            i.getCurrentStatus() == DeliveryStatus.IN_TRANSIT
                            || i.getCurrentStatus() == DeliveryStatus.DELIVERED
                            || i.getCurrentStatus() == DeliveryStatus.DELIVERY_ATTEMPTED)
                    .toList();

            model.addAttribute("statuses", new DeliveryStatus[]{
                    DeliveryStatus.DELIVERY_ATTEMPTED,
                    DeliveryStatus.DELIVERED,
                    DeliveryStatus.DISPUTED
            });

        } else {

            items = deliveryItemService.getAllItems().stream()
                    .filter(i ->
                            i.getCurrentStatus() != DeliveryStatus.VERIFIED)
                    .toList();

            model.addAttribute("statuses", new DeliveryStatus[]{
                    DeliveryStatus.IN_TRANSIT,
                    DeliveryStatus.DISPUTED
            });
        }

        custodyTransferRepository.findAll().forEach(transfer ->
                itemCourierMap.put(
                        transfer.getDeliveryItem().getDeliveryId(),
                        transfer.getCourierName()
                ));

        List<String> destinations = items.stream()
                .map(DeliveryItem::getDestination)
                .distinct()
                .sorted()
                .toList();

        List<String> couriers = custodyTransferRepository.findAll().stream()
                .map(CustodyTransfer::getCourierName)
                .distinct()
                .sorted()
                .toList();

        model.addAttribute("items", items);
        model.addAttribute("destinations", destinations);
        model.addAttribute("couriers", couriers);
        model.addAttribute("itemCourierMap", itemCourierMap);
        model.addAttribute("currentUser", currentUser);
        model.addAttribute("isCourier", role == Role.COURIER);
        model.addAttribute("isRecipientStaff", role == Role.RECIPIENT_STAFF);

        return "status";
    }

    @PostMapping
    public String updateStatus(
            @RequestParam List<String> deliveryIds,
            @RequestParam DeliveryStatus statusValue,
            @RequestParam(required = false) String notes,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {

            User updatedBy = userService.findByEmail(authentication.getName())
                    .orElseThrow(() ->
                            new RuntimeException("User not found"));

            for (String deliveryId : deliveryIds) {

                DeliveryItem item =
                        deliveryItemService.updateStatus(
                                deliveryId,
                                statusValue,
                                updatedBy
                        );

                DeliveryStatusUpdate statusUpdate =
                        new DeliveryStatusUpdate();

                statusUpdate.setDeliveryItem(item);
                statusUpdate.setStatusValue(statusValue);
                statusUpdate.setUpdatedBy(updatedBy);
                statusUpdate.setNotes(notes);

                statusUpdateRepository.save(statusUpdate);
            }

            redirectAttributes.addFlashAttribute(
                    "success",
                    deliveryIds.size()
                            + " item(s) updated to "
                            + statusValue
                            + " successfully!"
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );
        }

        return "redirect:/status";
    }
}