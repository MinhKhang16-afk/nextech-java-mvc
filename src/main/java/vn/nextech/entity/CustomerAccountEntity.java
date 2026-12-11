package vn.nextech.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "tai_khoan")
public class CustomerAccountEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tai_khoan_id")
    private Long id;

    @Column(name = "ho_ten", nullable = false, length = 120)
    private String fullName;

    @Column(name = "email", nullable = false, length = 190, unique = true)
    private String email;

    @Column(name = "so_dien_thoai", nullable = false, length = 20)
    private String phone;

    @Column(name = "mat_khau_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "trang_thai", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "ngay_sinh")
    private LocalDate birthDate;

    @Column(name = "avatar_path", length = 255)
    private String avatarPath;

    @OneToMany(mappedBy = "account", fetch = FetchType.LAZY,
            cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CustomerAddressEntity> addresses = new ArrayList<>();

    @OneToOne(mappedBy = "account", fetch = FetchType.LAZY)
    private LoyaltyWalletEntity loyaltyWallet;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "tai_khoan_yeu_thich",
        joinColumns = @JoinColumn(name = "tai_khoan_id"),
        inverseJoinColumns = @JoinColumn(name = "san_pham_id")
    )
    private Set<ProductEntity> wishlistProducts = new HashSet<>();

    @OneToMany(mappedBy = "account", fetch = FetchType.LAZY)
    private List<ProductReviewEntity> reviews = new ArrayList<>();

    protected CustomerAccountEntity() {
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDate getBirthDate() { return birthDate; }
    public String getAvatarPath() { return avatarPath; }
    public List<CustomerAddressEntity> getAddresses() { return addresses; }
    public LoyaltyWalletEntity getLoyaltyWallet() { return loyaltyWallet; }
    public Set<ProductEntity> getWishlistProducts() { return wishlistProducts; }
    public List<ProductReviewEntity> getReviews() { return reviews; }

    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public void setActive(boolean active) { this.active = active; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public void setAvatarPath(String avatarPath) { this.avatarPath = avatarPath; }

    public void addAddress(CustomerAddressEntity address) {
        addresses.add(address);
        address.setAccount(this);
    }

    public void removeAddress(CustomerAddressEntity address) {
        addresses.remove(address);
        address.setAccount(null);
    }
}
