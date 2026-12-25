package vn.nextech.model;

import java.time.LocalDateTime;

public record InventoryProduct(
    int id,
    String sku,
    String name,
    String categoryName,
    String image,
    long originalPrice,
    int stock,
    int defectiveStock,
    int workshopStock,
    long unitsSoldLastMonth,
    LocalDateTime lastSoldAt,
    Integer discountPercent
) {
    public boolean lowStock() { return stock <= 5; }
    public boolean stagnant() { return stock > 0 && unitsSoldLastMonth == 0; }
}
