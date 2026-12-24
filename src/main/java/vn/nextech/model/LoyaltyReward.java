package vn.nextech.model;

public record LoyaltyReward(
    long id,
    String code,
    String title,
    String description,
    long pointsCost,
    long discountAmount,
    long minimumOrderAmount,
    int validDays,
    String minimumTierCode
) {}
