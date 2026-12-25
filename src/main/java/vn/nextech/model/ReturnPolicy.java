package vn.nextech.model;

import java.time.LocalDateTime;

/**
 * Customer-facing after-sales eligibility calculated from the order completion time.
 */
public record ReturnPolicy(
    LocalDateTime completedAt,
    LocalDateTime returnDeadline,
    int returnWindowDays,
    boolean returnEligible
) {}
