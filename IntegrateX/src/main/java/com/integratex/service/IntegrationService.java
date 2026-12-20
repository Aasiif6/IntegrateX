package com.integratex.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.integratex.dto.IntegrationRequest;
import com.integratex.dto.IntegrationResponse;
import com.integratex.entity.Integration;
import com.integratex.exception.DuplicateResourceException;
import com.integratex.exception.ResourceNotFoundException;
import com.integratex.repository.IntegrationRepository;
import com.integratex.repository.TransactionRepository;

@Service
public class IntegrationService {

    private final IntegrationRepository integrationRepository;
    private final TransactionRepository transactionRepository;

    public IntegrationService(IntegrationRepository integrationRepository,
                              TransactionRepository transactionRepository) {
        this.integrationRepository = integrationRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public IntegrationResponse create(IntegrationRequest request) {
        String name = request.name().trim();
        if (integrationRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("An integration named '" + name + "' already exists");
        }

        Integration integration = new Integration();
        integration.setName(name);
        integration.setEndpointUrl(request.endpointUrl().trim());
        integration.setHttpMethod(request.httpMethod());
        integration.setDescription(request.description());
        integration.setActive(request.active() == null || request.active());

        return IntegrationResponse.from(integrationRepository.save(integration));
    }

    @Transactional(readOnly = true)
    public List<IntegrationResponse> findAll() {
        return integrationRepository.findAll().stream()
                .map(IntegrationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public IntegrationResponse findById(Long id) {
        return IntegrationResponse.from(getEntity(id));
    }

    @Transactional
    public IntegrationResponse update(Long id, IntegrationRequest request) {
        Integration integration = getEntity(id);

        String name = request.name().trim();
        if (integrationRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("An integration named '" + name + "' already exists");
        }

        integration.setName(name);
        integration.setEndpointUrl(request.endpointUrl().trim());
        integration.setHttpMethod(request.httpMethod());
        integration.setDescription(request.description());
        if (request.active() != null) {
            integration.setActive(request.active());
        }

        return IntegrationResponse.from(integrationRepository.save(integration));
    }

    /** Deletes the integration together with its transaction history. */
    @Transactional
    public void delete(Long id) {
        Integration integration = getEntity(id);
        transactionRepository.deleteByIntegrationId(id);
        integrationRepository.delete(integration);
    }

    /** Used by other services that need the entity itself. */
    @Transactional(readOnly = true)
    public Integration getEntity(Long id) {
        return integrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Integration not found with id " + id));
    }
}