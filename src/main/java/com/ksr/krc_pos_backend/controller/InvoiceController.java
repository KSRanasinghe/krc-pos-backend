package com.ksr.krc_pos_backend.controller;

import com.ksr.krc_pos_backend.dto.InvoiceSummaryDto;
import com.ksr.krc_pos_backend.model.enums.InvoiceStatus;
import com.ksr.krc_pos_backend.service.InvoiceService;
import com.ksr.krc_pos_backend.util.PdfResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping
    public ResponseEntity<Page<InvoiceSummaryDto>> getAllInvoices(
            @RequestParam(required = false) String invNo,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) InvoiceStatus status,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(invoiceService.getAllInvoices(invNo, phone, status, pageable));
    }

    @PostMapping("/{orderUuid}")
    public ResponseEntity<byte[]> createInvoice(
            @PathVariable UUID orderUuid, @RequestParam(defaultValue = "0") Double discount) throws Exception {
        PdfResponse response = invoiceService.createInvoice(orderUuid, discount);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + response.getFileName() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(response.getPdf());
    }

    @GetMapping("/{uuid}/pdf")
    public ResponseEntity<byte[]> getInvoicePdf(@PathVariable UUID uuid) throws Exception {
        PdfResponse response = invoiceService.getInvoicePdf(uuid);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + response.getFileName() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(response.getPdf());
    }

    @GetMapping("/{uuid}")
    public ResponseEntity<InvoiceSummaryDto> getInvoice(@PathVariable UUID uuid) throws Exception {
        return ResponseEntity.ok(invoiceService.getInvoice(uuid));
    }
}
