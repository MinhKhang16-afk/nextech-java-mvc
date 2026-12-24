package vn.nextech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tai_khoan_dia_chi")
public class CustomerAddressEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dia_chi_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tai_khoan_id", nullable = false)
    private CustomerAccountEntity account;

    @Column(name = "nhan_dan", nullable = false, length = 60)
    private String label;

    @Column(name = "nguoi_nhan", nullable = false, length = 120)
    private String recipientName;

    @Column(name = "so_dien_thoai", nullable = false, length = 20)
    private String phone;

    @Column(name = "dia_chi", nullable = false, length = 255)
    private String address;

    @Column(name = "mac_dinh", nullable = false)
    private boolean defaultAddress;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected CustomerAddressEntity() {
    }

    public Long getId() { return id; }
    public CustomerAccountEntity getAccount() { return account; }
    public String getLabel() { return label; }
    public String getRecipientName() { return recipientName; }
    public String getPhone() { return phone; }
    public String getAddress() { return address; }
    public boolean isDefaultAddress() { return defaultAddress; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setAccount(CustomerAccountEntity account) { this.account = account; }
    public void setLabel(String label) { this.label = label; }
    public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setAddress(String address) { this.address = address; }
    public void setDefaultAddress(boolean defaultAddress) { this.defaultAddress = defaultAddress; }
}
