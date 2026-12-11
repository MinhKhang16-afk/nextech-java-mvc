package vn.nextech.model;

import java.time.LocalDateTime;

public record ProductReview(
    long id,
    long orderId,
    long productId,
    String productName,
    String orderCode,
    String customerName,
    int rating,
    String title,
    String content,
    String status,
    String moderationNote,
    LocalDateTime createdAt
) {
}
