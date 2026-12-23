package com.saurabh.orderservice.outbox;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    /** Oldest first, so events of the same order keep their order. */
    List<OutboxEvent> findTop50ByPublishedAtIsNullOrderByIdAsc();

    @Modifying
    @Transactional
    @Query("UPDATE OutboxEvent e SET e.publishedAt = :now WHERE e.id = :id")
    int markPublished(@Param("id") Long id, @Param("now") LocalDateTime now);
}