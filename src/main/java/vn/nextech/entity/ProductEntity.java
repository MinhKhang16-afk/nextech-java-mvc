package vn.nextech.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Formula;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "san_pham")
public class ProductEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "san_pham_id")
    private Integer id;

    @Column(name = "ma_san_pham", nullable = false, length = 30, unique = true)
    private String sku;

    @Column(name = "ten_san_pham", nullable = false, length = 150)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "danh_muc_id", nullable = false)
    private CategoryEntity category;

    @Column(name = "mo_ta", columnDefinition = "TEXT")
    private String description;

    @Column(name = "thong_so", columnDefinition = "TEXT")
    private String specifications;

    @Column(name = "hinh_anh", length = 255)
    private String image;

    @Column(name = "gia_ban", nullable = false, precision = 12, scale = 0)
    private BigDecimal price;

    @Column(name = "phan_tram_giam")
    private Integer discountPercent;

    @Column(name = "sale_bat_dau")
    private LocalDateTime saleStartsAt;

    @Column(name = "sale_ket_thuc")
    private LocalDateTime saleEndsAt;

    @Formula("(CASE WHEN phan_tram_giam IS NOT NULL AND phan_tram_giam > 0 " +
             "AND (sale_bat_dau IS NULL OR sale_bat_dau <= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR)) " +
             "AND (sale_ket_thuc IS NULL OR sale_ket_thuc >= DATE_ADD(UTC_TIMESTAMP(), INTERVAL 7 HOUR)) " +
             "THEN FLOOR(gia_ban * (100 - phan_tram_giam) / 100) ELSE gia_ban END)")
    private BigDecimal currentPrice;

    @Column(name = "so_luong_ton", nullable = false)
    private Integer stock;

    @Column(name = "noi_bat", nullable = false)
    private boolean featured;

    @Column(name = "trang_thai", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "product", fetch = FetchType.LAZY)
    private List<ProductReviewEntity> reviews = new ArrayList<>();

    @ManyToMany(mappedBy = "wishlistProducts", fetch = FetchType.LAZY)
    private Set<CustomerAccountEntity> wishlistedBy = new HashSet<>();

    protected ProductEntity() {
    }

    public Integer getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public CategoryEntity getCategory() { return category; }
    public String getDescription() { return description; }
    public String getSpecifications() { return specifications; }
    public String getImage() { return image; }
    public BigDecimal getPrice() { return price; }
    public Integer getDiscountPercent() { return discountPercent; }
    public LocalDateTime getSaleStartsAt() { return saleStartsAt; }
    public LocalDateTime getSaleEndsAt() { return saleEndsAt; }
    public BigDecimal getCurrentPrice() { return currentPrice == null ? price : currentPrice; }
    public Integer getActiveDiscountPercent() {
        LocalDateTime now = LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        boolean started = saleStartsAt == null || !now.isBefore(saleStartsAt);
        boolean notEnded = saleEndsAt == null || !now.isAfter(saleEndsAt);
        return discountPercent != null && discountPercent > 0 && started && notEnded
            ? discountPercent : null;
    }
    public Integer getStock() { return stock; }
    public boolean isFeatured() { return featured; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<ProductReviewEntity> getReviews() { return reviews; }
    public Set<CustomerAccountEntity> getWishlistedBy() { return wishlistedBy; }

    public void setSku(String sku) { this.sku = sku; }
    public void setName(String name) { this.name = name; }
    public void setCategory(CategoryEntity category) { this.category = category; }
    public void setDescription(String description) { this.description = description; }
    public void setSpecifications(String specifications) { this.specifications = specifications; }
    public void setImage(String image) { this.image = image; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setStock(Integer stock) { this.stock = stock; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public void setActive(boolean active) { this.active = active; }
}
