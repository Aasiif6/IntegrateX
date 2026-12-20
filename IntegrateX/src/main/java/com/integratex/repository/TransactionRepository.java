package com.integratex.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.integratex.entity.Transaction;
import com.integratex.entity.TransactionStatus;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @EntityGraph(attributePaths = "integration")
    List<Transaction> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "integration")
    List<Transaction> findByStatusOrderByCreatedAtDesc(TransactionStatus status);

    @EntityGraph(attributePaths = "integration")
    List<Transaction> findTop10ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = "integration")
    Optional<Transaction> findWithIntegrationById(Long id);

    long countByStatus(TransactionStatus status);

    long countByIntegrationId(Long integrationId);

    /**
     * Search across all statuses. The pattern must be lower-case and already
     * wrapped in wildcards by the caller, e.g. "%payment%".
     */
    @Query("""
            SELECT t FROM Transaction t JOIN FETCH t.integration i
            WHERE LOWER(i.name) LIKE :pattern
               OR LOWER(COALESCE(t.errorMessage, '')) LIKE :pattern
               OR CAST(t.id AS string) LIKE :pattern
            ORDER BY t.createdAt DESC
            """)
    List<Transaction> search(@Param("pattern") String pattern);

    /** Same search, restricted to one status. */
    @Query("""
            SELECT t FROM Transaction t JOIN FETCH t.integration i
            WHERE t.status = :status
              AND (LOWER(i.name) LIKE :pattern
                   OR LOWER(COALESCE(t.errorMessage, '')) LIKE :pattern
                   OR CAST(t.id AS string) LIKE :pattern)
            ORDER BY t.createdAt DESC
            """)
    List<Transaction> searchByStatus(@Param("status") TransactionStatus status,
                                     @Param("pattern") String pattern);

    @Modifying
    @Query("DELETE FROM Transaction t WHERE t.integration.id = :integrationId")
    int deleteByIntegrationId(@Param("integrationId") Long integrationId);
}