package com.integratex.dto;

import com.integratex.entity.HttpMethodType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record IntegrationRequest(

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name,

        @NotBlank(message = "Endpoint URL is required")
        @Size(max = 500, message = "Endpoint URL must be at most 500 characters")
        @Pattern(regexp = "^https?://.+", message = "Endpoint URL must start with http:// or https://")
        String endpointUrl,

        @NotNull(message = "HTTP method is required (GET or POST)")
        HttpMethodType httpMethod,

        @Size(max = 500, message = "Description must be at most 500 characters")
        String description,

        Boolean active
) {
}