package com.integratex.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.integratex.entity.WebhookEvent;

@Repository
public interface WebhookEventRepository extends JpaRepository<WebhookEvent, Long> {

    boolean existsByEventId(String eventId);

    Optional<WebhookEvent> findByEventId(String eventId);

    List<WebhookEvent> findAllByOrderByReceivedAtDesc();
}