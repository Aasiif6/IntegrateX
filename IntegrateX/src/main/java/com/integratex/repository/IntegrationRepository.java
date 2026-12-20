package com.integratex.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.integratex.entity.Integration;

@Repository
public interface IntegrationRepository extends JpaRepository<Integration, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    long countByActive(boolean active);
}