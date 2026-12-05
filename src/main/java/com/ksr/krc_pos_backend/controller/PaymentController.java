package com.ksr.krc_pos_backend.controller;

import com.ksr.krc_pos_backend.dto.PaymentReqDto;
import com.ksr.krc_pos_backend.dto.PaymentResDto;
import com.ksr.krc_pos_backend.service.PaymentService;
import com.ksr.krc_pos_backend.util.PdfResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {
    private final PaymentService paymentService;

    @GetMapping
    public ResponseEntity<Page<PaymentResDto>> getAllPayments(
            @RequestParam(required = false) String phone,
            @PageableDefault(size = 10, sort = "paidAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(paymentService.getAllPayments(phone, pageable));
    }

    @PostMapping
    public ResponseEntity<byte[]> createPayment(@Valid @RequestBody PaymentReqDto paymentReqDto)
            throws Exception {
        PdfResponse response = paymentService.createPayment(paymentReqDto);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=" + response.getFileName() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(response.getPdf());
    }

    @GetMapping("/{uuid}/pdf")
    public ResponseEntity<byte[]> getPaymentPdf(@PathVariable UUID uuid) throws Exception {
        PdfResponse response = paymentService.getPaymentPdf(uuid);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=" + response.getFileName() + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(response.getPdf());
    }
}
