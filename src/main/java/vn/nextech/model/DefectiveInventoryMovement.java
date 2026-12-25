package vn.nextech.model;

import java.time.LocalDateTime;

public record DefectiveInventoryMovement(
    long id,
    int productId,
    String sku,
    String productName,
    String stockType,
    String movementType,
    int quantity,
    int stockBefore,
    int stockAfter,
    Long returnRequestId,
    String note,
    LocalDateTime createdAt
) {}
