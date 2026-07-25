package com.jkuat.maildelivery.controller;

import com.jkuat.maildelivery.model.AuditLog;
import com.jkuat.maildelivery.model.DeliveryItem;
import com.jkuat.maildelivery.model.Dispute;
import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.AuditLogService;
import com.jkuat.maildelivery.service.DeliveryItemService;
import com.jkuat.maildelivery.service.DisputeService;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@RequestMapping("/reports")
public class ReportController {

    private final DeliveryItemService deliveryItemService;
    private final DisputeService disputeService;
    private final UserService userService;
    private final AuditLogService auditLogService;

    @GetMapping
    public String showReports(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String packageId,
            Model model,
            Authentication authentication) {

        User currentUser = userService.findByEmail(authentication.getName())
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<DeliveryItem> allItems = deliveryItemService.getAllItems();

        // --- Summary counts ---
        long inTransitCount  = allItems.stream().filter(i -> i.getCurrentStatus() == DeliveryItem.DeliveryStatus.IN_TRANSIT).count();
        long deliveredCount  = allItems.stream().filter(i -> i.getCurrentStatus() == DeliveryItem.DeliveryStatus.DELIVERED).count();
        long verifiedCount   = allItems.stream().filter(i -> i.getCurrentStatus() == DeliveryItem.DeliveryStatus.VERIFIED).count();
        long disputedCount   = allItems.stream().filter(i -> i.getCurrentStatus() == DeliveryItem.DeliveryStatus.DISPUTED).count();
        long criticalCount   = allItems.stream().filter(i -> i.getPriority() == DeliveryItem.Priority.CRITICAL).count();
        long urgentCount     = allItems.stream().filter(i -> i.getPriority() == DeliveryItem.Priority.URGENT).count();

        model.addAttribute("totalItems",       allItems.size());
        model.addAttribute("inTransitCount",   inTransitCount);
        model.addAttribute("deliveredCount",   deliveredCount);
        model.addAttribute("verifiedCount",    verifiedCount);
        model.addAttribute("disputedCount",    disputedCount);
        model.addAttribute("criticalCount",    criticalCount);
        model.addAttribute("urgentCount",      urgentCount);
        model.addAttribute("openDisputesCount", disputeService.getOpenDisputes().size());
        model.addAttribute("totalUsers",       userService.getAllUsers().size());

        // --- Month/year filter ---
        int currentYear = java.time.Year.now().getValue();
        List<Integer> availableYears = allItems.stream()
                .map(i -> i.getCreatedAt().getYear())
                .distinct().sorted(Comparator.reverseOrder())
                .collect(Collectors.toList());
        if (availableYears.isEmpty()) availableYears.add(currentYear);

        int selectedYear  = (year  != null) ? year  : currentYear;
        int selectedMonth = (month != null) ? month : java.time.LocalDate.now().getMonthValue();

        List<DeliveryItem> filteredItems = allItems.stream()
                .filter(i -> i.getCreatedAt().getYear()       == selectedYear
                          && i.getCreatedAt().getMonthValue() == selectedMonth)
                .collect(Collectors.toList());

        List<Map<String, Object>> months = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("value", m);
            entry.put("name", Month.of(m).getDisplayName(TextStyle.FULL, Locale.ENGLISH));
            months.add(entry);
        }

        model.addAttribute("months",         months);
        model.addAttribute("availableYears", availableYears);
        model.addAttribute("selectedMonth",  selectedMonth);
        model.addAttribute("selectedYear",   selectedYear);
        model.addAttribute("filteredItems",  filteredItems);
        model.addAttribute("allItems",       allItems);

        // --- Per-package lookup ---
        if (packageId != null && !packageId.isBlank()) {
            try {
                DeliveryItem item = deliveryItemService.getById(packageId.trim().toUpperCase());
                Optional<Dispute> dispute = disputeService.getDisputeForItem(item);
                boolean isDelivered = item.getCurrentStatus() == DeliveryItem.DeliveryStatus.DELIVERED
                                   || item.getCurrentStatus() == DeliveryItem.DeliveryStatus.VERIFIED;
                List<AuditLog> logs = auditLogService.getAuditTrail(item);  // fixed method name
                model.addAttribute("pkgItem",       item);
                model.addAttribute("pkgDispute",    dispute.orElse(null));
                model.addAttribute("pkgDelivered",  isDelivered);
                model.addAttribute("pkgHasDispute", dispute.isPresent());
                model.addAttribute("pkgLogs",       logs);
            } catch (RuntimeException e) {
                model.addAttribute("pkgNotFound",   true);
                model.addAttribute("pkgSearchedId", packageId);
            }
        }

        model.addAttribute("packageId",   packageId);
        model.addAttribute("currentUser", currentUser);
        return "reports";
    }

    @GetMapping("/export")
    public void exportMonthlySummary(
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            HttpServletResponse response) {

        try {
            List<DeliveryItem> allItems = deliveryItemService.getAllItems();
            
            int selectedYear  = (year  != null) ? year  : java.time.Year.now().getValue();
            int selectedMonth = (month != null) ? month : java.time.LocalDate.now().getMonthValue();

            List<DeliveryItem> filteredItems = allItems.stream()
                    .filter(i -> i.getCreatedAt().getYear()       == selectedYear
                              && i.getCreatedAt().getMonthValue() == selectedMonth)
                    .collect(Collectors.toList());

            Workbook workbook = new XSSFWorkbook();
            Sheet sheet = workbook.createSheet("Monthly Summary");

            Row headerRow = sheet.createRow(0);
            String[] columns = {"Delivery ID", "Sender", "Recipient", "Destination", "Priority", "Status", "Date Added"};
            for (int i = 0; i < columns.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(columns[i]);
                CellStyle headerStyle = workbook.createCellStyle();
                Font headerFont = workbook.createFont();
                headerFont.setBold(true);
                headerStyle.setFont(headerFont);
                cell.setCellStyle(headerStyle);
            }

            int rowNum = 1;
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
            for (DeliveryItem item : filteredItems) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(item.getDeliveryId());
                row.createCell(1).setCellValue(item.getSenderName());
                row.createCell(2).setCellValue(item.getRecipient() != null ? item.getRecipient().getFullName() : "");
                row.createCell(3).setCellValue(item.getDestination());
                row.createCell(4).setCellValue(item.getPriority().name());
                row.createCell(5).setCellValue(item.getCurrentStatus().name());
                row.createCell(6).setCellValue(item.getCreatedAt() != null ? item.getCreatedAt().format(fmt) : "");
            }

            for (int i = 0; i < columns.length; i++) {
                sheet.autoSizeColumn(i);
            }

            String filename = "MailDelivery_Summary_" + selectedYear + "_" + selectedMonth + ".xlsx";
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment; filename=" + filename);

            OutputStream outputStream = response.getOutputStream();
            workbook.write(outputStream);
            workbook.close();
            outputStream.flush();

        } catch (Exception e) {
            throw new RuntimeException("Error generating Excel report", e);
        }
    }
}