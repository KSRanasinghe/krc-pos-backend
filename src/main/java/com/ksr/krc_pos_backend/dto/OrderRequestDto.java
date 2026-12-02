package com.ksr.krc_pos_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OrderRequestDto {
    @NotNull(message = "Customer is required")
    @Valid
    private CustomerReqDto customer;

    @NotEmpty(message = "At least one order item is required")
    @Valid
    private List<OrderItemReqDto> orderItems;
}
