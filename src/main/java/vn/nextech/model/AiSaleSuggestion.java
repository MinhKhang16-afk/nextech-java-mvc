package vn.nextech.model;

public record AiSaleSuggestion(
    int productId,
    String sku,
    String name,
    int discountPercent,
    String reason,
    long originalPrice,
    long discountedPrice,
    int stock,
    long unitsSoldLastMonth
) {}
