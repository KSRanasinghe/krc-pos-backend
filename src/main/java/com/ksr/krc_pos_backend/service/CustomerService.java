package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.CustomerReqDto;
import com.ksr.krc_pos_backend.dto.CustomerResDto;
import com.ksr.krc_pos_backend.model.Customer;
import com.ksr.krc_pos_backend.repo.CustomerRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerService {

    private final CustomerRepo customerRepo;
    private final AllocationService allocationService;

    public Customer createCustomer(CustomerReqDto customerResDto) {
        Customer customer = Customer.builder()
                .name(customerResDto.getName())
                .phone(customerResDto.getPhone())
                .note(customerResDto.getNote())
                .build();

        Customer savedCustomer = customerRepo.save(customer);

        log.info("Created new customer {} ({})", savedCustomer.getName(), savedCustomer.getPhone());

        return savedCustomer;
    }

    public Page<CustomerResDto> getAllCustomers(String phone, Pageable pageable) {
        return customerRepo.findByPhoneContaining(phone != null ? phone : "", pageable)
                .map(customer -> CustomerResDto.builder()
                        .uuid(customer.getUuid())
                        .name(customer.getName())
                        .phone(customer.getPhone())
                        .note(customer.getNote())
                        .walletBalance(customer.getWalletBalance())
                        .due(allocationService.calculateTotalDue(customer))
                        .build());
    }
}
