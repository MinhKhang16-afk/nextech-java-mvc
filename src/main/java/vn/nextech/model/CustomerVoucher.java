package vn.nextech.model;

import java.time.LocalDateTime;

public record CustomerVoucher(
    long id,
    String code,
    String title,
    String description,
    long discountAmount,
    long minimumOrderAmount,
    LocalDateTime acquiredAt,
    LocalDateTime expiresAt,
    LocalDateTime usedAt,
    Long usedOrderId,
    boolean available
) {}
