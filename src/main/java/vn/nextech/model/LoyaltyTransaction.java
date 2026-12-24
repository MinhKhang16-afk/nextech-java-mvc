package vn.nextech.model;

import java.time.LocalDateTime;

public record LoyaltyTransaction(
    long id,
    String type,
    long points,
    String description,
    String invoiceCode,
    Long orderId,
    LocalDateTime createdAt
) {}
