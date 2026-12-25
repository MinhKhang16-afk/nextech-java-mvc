package vn.nextech.model;

import java.time.LocalDateTime;

public record PurchaseItem(
    long orderId, String orderCode, String orderStatus, LocalDateTime purchasedAt,
    int productId, String productName, int purchasedQuantity, long unitPrice
) {}
