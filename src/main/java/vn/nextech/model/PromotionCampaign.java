package vn.nextech.model;

import java.time.LocalDateTime;

public record PromotionCampaign(
    long id, String code, String name, String discountType,
    long discountValue, long minimumOrder, long maximumDiscount,
    LocalDateTime startsAt, LocalDateTime endsAt,
    Integer usageLimit, int usedCount, int perCustomerLimit,
    boolean active
) {}
