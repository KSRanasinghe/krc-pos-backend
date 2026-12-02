package com.ksr.krc_pos_backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DesignTaskDto {
    private UUID uuid;

    @NotBlank(message = "Name is required")
    private String name;

    private Boolean isActive;
}
