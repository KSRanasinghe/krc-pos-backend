package com.ksr.krc_pos_backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class CustomerReqDto {
    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Phone Number is required")
    @Pattern(
            regexp = "^07[01245678](?!(\\d)\\1{6})\\d{7}$",
            message = "Must be a valid mobile number"
    )
    private String phone;

    @NotBlank(message = "Note is required")
    private String note;
}
