package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.CustodyTransfer;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.OtpVerification;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.CustodyTransferRepository;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.OtpService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
@RequestMapping("/otp")
public class OtpController {

    private final OtpService otpService;
    private final DeliveryItemService deliveryItemService;
    private final CustodyTransferRepository custodyTransferRepository;
    private final UserService userService;

    @GetMapping
    public String showOtpPage(Model model, Authentication authentication) {
        List<DeliveryItem> deliveredItems = deliveryItemService
                .getItemsByStatus(DeliveryItem.DeliveryStatus.DELIVERED);

        List<String> destinations = deliveredItems.stream()
                .map(DeliveryItem::getDestination)
                .distinct().sorted().toList();

        Map<String, String> itemCourierMap = new HashMap<>();
        custodyTransferRepository.findAll().forEach(transfer ->
                itemCourierMap.put(
                        transfer.getDeliveryItem().getDeliveryId(),
                        transfer.getCourierName()));

        List<String> couriers = custodyTransferRepository.findAll()
                .stream().map(CustodyTransfer::getCourierName)
                .distinct().sorted().toList();

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        model.addAttribute("deliveredItems", deliveredItems);
        model.addAttribute("destinations", destinations);
        model.addAttribute("couriers", couriers);
        model.addAttribute("itemCourierMap", itemCourierMap);
        model.addAttribute("currentUser", currentUser);
        return "otp";
    }

    @PostMapping("/send")
    public String sendOtp(
            @RequestParam String deliveryId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User staffUser = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            DeliveryItem item = deliveryItemService.getById(deliveryId);
            User packageRecipient = item.getRecipient();

            otpService.generateAndSendOtp(deliveryId, staffUser);

            redirectAttributes.addFlashAttribute("success",
                    "OTP sent to " + packageRecipient.getFullName() + " successfully.");
            redirectAttributes.addFlashAttribute("otpSent", true);
            redirectAttributes.addFlashAttribute("deliveryId", deliveryId);

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/otp";
    }

    @PostMapping("/verify")
    public String verifyOtp(
            @RequestParam String deliveryId,
            @RequestParam String otpCode,
            @RequestParam(required = false) String recipientIdNumber,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            User staffUser = userService.findByEmail(authentication.getName())
                    .orElseThrow(() -> new RuntimeException("User not found"));

            otpService.verifyOtp(deliveryId, otpCode, staffUser, recipientIdNumber);

            redirectAttributes.addFlashAttribute("success",
                    "Delivery " + deliveryId + " confirmed successfully!");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/otp";
    }
}