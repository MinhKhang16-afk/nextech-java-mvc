package vn.nextech.model;

import java.time.LocalDateTime;

public record ReturnRequest(
    long id, long orderId, String orderCode, long accountId,
    int productId, String productName, int quantity,
    String requestType, String reason, String status,
    String adminNote, boolean restocked, LocalDateTime createdAt, LocalDateTime updatedAt
) {}
