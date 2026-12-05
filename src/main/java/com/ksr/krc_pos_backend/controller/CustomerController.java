package com.ksr.krc_pos_backend.controller;

import com.ksr.krc_pos_backend.dto.CustomerResDto;
import com.ksr.krc_pos_backend.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;

    @GetMapping
    public ResponseEntity<Page<CustomerResDto>> getAllCustomers(
            @RequestParam(required = false) String phone,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(customerService.getAllCustomers(phone, pageable));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<CustomerResDto>> searchByPhone(
            @RequestParam String phone,
            @PageableDefault(size = 10, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(customerService.getAllCustomers(phone, pageable));
    }
}
