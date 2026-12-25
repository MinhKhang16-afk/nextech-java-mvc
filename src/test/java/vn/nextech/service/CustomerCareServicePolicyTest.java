package vn.nextech.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CustomerCareServicePolicyTest {
    @Test
    void warrantyUsesOneToOneWithinFirstFiveDaysFromOriginalPurchase() {
        LocalDateTime purchasedAt = LocalDateTime.of(2026, 1, 1, 10, 0);

        assertEquals("DOI_1_1",
            CustomerCareService.warrantyMethod(purchasedAt, purchasedAt));
        assertEquals("DOI_1_1",
            CustomerCareService.warrantyMethod(purchasedAt, purchasedAt.plusDays(5)));
        assertEquals("SUA_CHUA",
            CustomerCareService.warrantyMethod(purchasedAt, purchasedAt.plusDays(5).plusSeconds(1)));
    }

    @Test
    void warrantyExpiryAlwaysUsesOriginalPurchaseDatePlusOneCalendarMonth() {
        LocalDateTime purchasedAt = LocalDateTime.of(2026, 1, 31, 14, 30);

        assertEquals(LocalDateTime.of(2026, 2, 28, 14, 30),
            CustomerCareService.warrantyExpiry(purchasedAt));
    }
}
