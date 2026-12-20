package com.integratex.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.integratex.dto.IntegrationRequest;
import com.integratex.dto.IntegrationResponse;
import com.integratex.entity.HttpMethodType;
import com.integratex.entity.Integration;
import com.integratex.exception.DuplicateResourceException;
import com.integratex.exception.ResourceNotFoundException;
import com.integratex.repository.IntegrationRepository;
import com.integratex.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class IntegrationServiceTest {

    @Mock
    private IntegrationRepository integrationRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @InjectMocks
    private IntegrationService service;

    private Integration existing(Long id, String name) {
        Integration integration = new Integration();
        integration.setId(id);
        integration.setName(name);
        integration.setEndpointUrl("http://localhost:8080/mock-api/payments");
        integration.setHttpMethod(HttpMethodType.POST);
        integration.setActive(true);
        return integration;
    }

    private IntegrationRequest request(String name, Boolean active) {
        return new IntegrationRequest(name, "http://localhost:8080/mock-api/orders",
                HttpMethodType.POST, "A description", active);
    }

    @Test
    void create_savesAndReturnsIntegration() {
        when(integrationRepository.existsByNameIgnoreCase("Order Service")).thenReturn(false);
        when(integrationRepository.save(any(Integration.class))).thenAnswer(invocation -> {
            Integration saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        IntegrationResponse response = service.create(request("  Order Service  ", null));

        assertEquals(10L, response.id());
        assertEquals("Order Service", response.name());   // trimmed
        assertEquals(HttpMethodType.POST, response.httpMethod());
        assertTrue(response.active());                    // defaults to active
    }

    @Test
    void create_duplicateName_throwsAndDoesNotSave() {
        when(integrationRepository.existsByNameIgnoreCase("Order Service")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.create(request("Order Service", true)));

        verify(integrationRepository, never()).save(any(Integration.class));
    }

    @Test
    void findAll_returnsAllIntegrations() {
        when(integrationRepository.findAll())
                .thenReturn(List.of(existing(1L, "A"), existing(2L, "B")));

        List<IntegrationResponse> result = service.findAll();

        assertEquals(2, result.size());
        assertEquals("A", result.get(0).name());
        assertEquals("B", result.get(1).name());
    }

    @Test
    void findById_unknownId_throwsNotFound() {
        when(integrationRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    void update_changesFieldsAndCanDeactivate() {
        Integration stored = existing(5L, "Old Name");
        when(integrationRepository.findById(5L)).thenReturn(Optional.of(stored));
        when(integrationRepository.existsByNameIgnoreCaseAndIdNot("New Name", 5L)).thenReturn(false);
        when(integrationRepository.save(any(Integration.class))).thenAnswer(inv -> inv.getArgument(0));

        IntegrationResponse response = service.update(5L, request("New Name", false));

        assertEquals("New Name", response.name());
        assertEquals("http://localhost:8080/mock-api/orders", response.endpointUrl());
        assertFalse(response.active());
    }

    @Test
    void update_nameUsedByAnotherIntegration_throwsDuplicate() {
        when(integrationRepository.findById(5L)).thenReturn(Optional.of(existing(5L, "Old Name")));
        when(integrationRepository.existsByNameIgnoreCaseAndIdNot("Taken", 5L)).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> service.update(5L, request("Taken", true)));

        verify(integrationRepository, never()).save(any(Integration.class));
    }

    @Test
    void delete_removesHistoryBeforeIntegration() {
        Integration stored = existing(7L, "To Delete");
        when(integrationRepository.findById(7L)).thenReturn(Optional.of(stored));

        service.delete(7L);

        InOrder order = inOrder(transactionRepository, integrationRepository);
        order.verify(transactionRepository).deleteByIntegrationId(7L);
        order.verify(integrationRepository).delete(stored);
    }

    @Test
    void delete_unknownId_throwsNotFound() {
        when(integrationRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.delete(404L));

        verify(integrationRepository, never()).delete(any(Integration.class));
    }
}