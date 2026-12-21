package com.olive.platform.review.repository;

import com.olive.platform.review.entity.ReviewQueueItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ReviewQueueItemRepository extends JpaRepository<ReviewQueueItem, UUID> {
    List<ReviewQueueItem> findByQueueStatusOrderByCreatedAtAsc(String queueStatus);
}
