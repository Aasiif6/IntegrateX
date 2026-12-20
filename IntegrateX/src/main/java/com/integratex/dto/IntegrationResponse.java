package com.integratex.dto;

import java.time.LocalDateTime;

import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;

public record IntegrationResponse(
        Long id,
        String name,
        String endpointUrl,
        HttpMethodType httpMethod,
        String description,
        boolean active,
        LocalDateTime createdAt
) {

    public static IntegrationResponse from(Integration integration) {
        return new IntegrationResponse(
                integration.getId(),
                integration.getName(),
                integration.getEndpointUrl(),
                integration.getHttpMethod(),
                integration.getDescription(),
                integration.isActive(),
                integration.getCreatedAt());
    }
}