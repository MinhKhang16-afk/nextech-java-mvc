package vn.nextech.model;

public enum LoyaltyTier {
    SILVER(0L, 100, "Silver", 10_000_000L),
    GOLD(10_000_000L, 120, "Gold", 30_000_000L),
    DIAMOND(30_000_000L, 150, "Diamond", Long.MAX_VALUE);

    private final long minimumSpend;
    private final int pointsMultiplierPercent;
    private final String displayName;
    private final long nextThreshold;

    LoyaltyTier(long minimumSpend, int pointsMultiplierPercent,
                String displayName, long nextThreshold) {
        this.minimumSpend = minimumSpend;
        this.pointsMultiplierPercent = pointsMultiplierPercent;
        this.displayName = displayName;
        this.nextThreshold = nextThreshold;
    }

    public long minimumSpend() { return minimumSpend; }
    public int pointsMultiplierPercent() { return pointsMultiplierPercent; }
    public String displayName() { return displayName; }
    public long nextThreshold() { return nextThreshold; }

    public static LoyaltyTier forAnnualSpend(long annualSpend) {
        if (annualSpend >= DIAMOND.minimumSpend) return DIAMOND;
        if (annualSpend >= GOLD.minimumSpend) return GOLD;
        return SILVER;
    }

    public LoyaltyTier nextTier() {
        return switch (this) {
            case SILVER -> GOLD;
            case GOLD -> DIAMOND;
            case DIAMOND -> null;
        };
    }
}
