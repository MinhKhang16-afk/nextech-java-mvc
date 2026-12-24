package vn.nextech.model;

public record Product(int id, String sku, String name, int categoryId, String categoryName,
                      String description, String specifications, String image,
                      long price, int stock, boolean featured, boolean active,
                      long originalPrice, Integer discountPercent) {
    public Product(int id, String sku, String name, int categoryId, String categoryName,
                   String description, String specifications, String image,
                   long price, int stock, boolean featured, boolean active) {
        this(id, sku, name, categoryId, categoryName, description, specifications, image,
             price, stock, featured, active, price, null);
    }

    public boolean discounted() {
        return discountPercent != null && discountPercent > 0 && price < originalPrice;
    }
}
