package vn.nextech.model;

import java.time.LocalDateTime;

/**
 * After-sales deadlines are measured from the purchase/order time.
 */
public record ReturnPolicy(
    LocalDateTime purchaseAt,
    LocalDateTime exchangeDeadline,
    LocalDateTime returnDeadline,
    LocalDateTime warrantyDeadline,
    int exchangeWindowDays,
    int warrantyWindowMonths,
    boolean exchangeEligible,
    boolean returnEligible,
    boolean warrantyEligible
) {
    public boolean anyEligible() {
        return exchangeEligible || returnEligible || warrantyEligible;
    }
}
