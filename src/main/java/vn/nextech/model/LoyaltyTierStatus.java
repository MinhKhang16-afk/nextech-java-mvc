package vn.nextech.model;

public record LoyaltyTierStatus(
    String code,
    String displayName,
    long annualSpend,
    int pointsMultiplierPercent,
    String nextTierName,
    long nextTierThreshold,
    long spendRemaining,
    int progressPercent
) {}
