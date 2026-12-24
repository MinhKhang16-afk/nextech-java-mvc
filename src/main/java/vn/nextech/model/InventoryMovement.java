package vn.nextech.model;

import java.time.LocalDateTime;

public record InventoryMovement(
    long id, int productId, String sku, String productName,
    String movementType, int quantity, int stockBefore,
    int stockAfter, LocalDateTime createdAt
) {}
