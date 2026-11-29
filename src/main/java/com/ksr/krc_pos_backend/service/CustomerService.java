package com.ksr.krc_pos_backend.service;

import com.ksr.krc_pos_backend.dto.CustomerReqDto;
import com.ksr.krc_pos_backend.dto.CustomerResDto;
import com.ksr.krc_pos_backend.model.Customer;
import com.ksr.krc_pos_backend.repo.CustomerRepo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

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

        return customerRepo.save(customer);
    }

    public List<CustomerResDto> getAllCustomers(String phone) {
        return customerRepo.findByPhoneContaining(phone != null ? phone : "")
                .stream()
                .map(customer -> CustomerResDto.builder()
                        .uuid(customer.getUuid())
                        .name(customer.getName())
                        .phone(customer.getPhone())
                        .note(customer.getNote())
                        .walletBalance(customer.getWalletBalance())
                        .due(allocationService.calculateTotalDue(customer))
                        .build())
                .collect(Collectors.toList());
    }
}
