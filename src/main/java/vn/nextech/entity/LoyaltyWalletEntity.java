package vn.nextech.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "nextech_loyalty_wallet")
public class LoyaltyWalletEntity {
    @Id
    @Column(name = "tai_khoan_id")
    private Long accountId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "tai_khoan_id")
    private CustomerAccountEntity account;

    @Column(name = "ma_thanh_vien", nullable = false, length = 32, unique = true)
    private String memberCode;

    @Column(name = "so_diem", nullable = false)
    private Long points;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected LoyaltyWalletEntity() {
    }

    public Long getAccountId() { return accountId; }
    public CustomerAccountEntity getAccount() { return account; }
    public String getMemberCode() { return memberCode; }
    public Long getPoints() { return points; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setAccount(CustomerAccountEntity account) { this.account = account; }
    public void setMemberCode(String memberCode) { this.memberCode = memberCode; }
    public void setPoints(Long points) { this.points = points; }
}
