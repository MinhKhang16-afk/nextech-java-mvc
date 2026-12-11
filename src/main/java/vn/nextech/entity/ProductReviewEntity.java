package vn.nextech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "danh_gia_san_pham",
       uniqueConstraints = @UniqueConstraint(
           name = "uq_danh_gia_don_hang_san_pham",
           columnNames = {"don_hang_id", "san_pham_id"}))
public class ProductReviewEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "danh_gia_id")
    private Long id;

    @Column(name = "don_hang_id", nullable = false)
    private Long orderId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tai_khoan_id", nullable = false)
    private CustomerAccountEntity account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "san_pham_id", nullable = false)
    private ProductEntity product;

    @Column(name = "so_sao", nullable = false)
    private Integer rating;

    @Column(name = "tieu_de", nullable = false, length = 120)
    private String title;

    @Column(name = "noi_dung", nullable = false, length = 2000)
    private String content;

    @Column(name = "trang_thai", nullable = false, length = 20)
    private String status = "CHO_DUYET";

    @Column(name = "ghi_chu_kiem_duyet", length = 255)
    private String moderationNote;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected ProductReviewEntity() {
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public CustomerAccountEntity getAccount() { return account; }
    public ProductEntity getProduct() { return product; }
    public Integer getRating() { return rating; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getStatus() { return status; }
    public String getModerationNote() { return moderationNote; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public void setAccount(CustomerAccountEntity account) { this.account = account; }
    public void setProduct(ProductEntity product) { this.product = product; }
    public void setRating(Integer rating) { this.rating = rating; }
    public void setTitle(String title) { this.title = title; }
    public void setContent(String content) { this.content = content; }
    public void setStatus(String status) { this.status = status; }
    public void setModerationNote(String moderationNote) { this.moderationNote = moderationNote; }
}
