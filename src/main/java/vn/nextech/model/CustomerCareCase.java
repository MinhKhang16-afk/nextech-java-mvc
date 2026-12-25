package vn.nextech.model;

import java.time.LocalDateTime;

public record CustomerCareCase(
    long id, long orderId, String orderCode, String customerName, String phone,
    int productId, String productName, String type, String warrantyMethod,
    int quantity, Integer replacementProductId, String replacementProductName,
    long refundAmount, boolean restockReturnedProduct, String reason, String status,
    LocalDateTime purchaseAt, LocalDateTime warrantyExpiresAt, String processingNote,
    LocalDateTime createdAt, LocalDateTime updatedAt
) {}
