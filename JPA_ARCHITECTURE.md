# JPA / Hibernate trong NexTech

## Mục tiêu

NexTech bổ sung Spring Data JPA và Hibernate song song với các repository JDBC hiện có. Việc bổ sung này không yêu cầu tạo bảng mới hoặc chuyển đổi dữ liệu đang lưu.

## An toàn schema

Cấu hình trong `application.properties`:

- `spring.jpa.hibernate.ddl-auto=none`: Hibernate không tự tạo, sửa hoặc xóa bảng.
- `spring.jpa.open-in-view=false`: không giữ EntityManager mở trong quá trình render Thymeleaf.
- JDBC hiện tại vẫn dùng cho các nghiệp vụ đang chạy.

Schema tiếp tục được quản lý bằng các file SQL hiện hữu trong thư mục `sql/`.

## Entity đã ánh xạ

| Entity | Bảng | Quan hệ |
|---|---|---|
| `CategoryEntity` | `danh_muc` | OneToMany với Product |
| `ProductEntity` | `san_pham` | ManyToOne Category; OneToMany Review; inverse ManyToMany Wishlist |
| `CustomerAccountEntity` | `tai_khoan` | OneToMany Address; OneToOne LoyaltyWallet; ManyToMany Wishlist |
| `CustomerAddressEntity` | `tai_khoan_dia_chi` | ManyToOne Account |
| `LoyaltyWalletEntity` | `nextech_loyalty_wallet` | OneToOne Account dùng khóa chính chung với `@MapsId` |
| `ProductReviewEntity` | `danh_gia_san_pham` | ManyToOne Account và Product |

Wishlist dùng bảng liên kết hiện có `tai_khoan_yeu_thich`. Cột `created_at` của bảng liên kết tiếp tục được MySQL tự gán giá trị mặc định.

## Spring Data Repository

Các repository mới đặt tại `vn.nextech.repository.jpa`, không thay thế repository JDBC cũ.

- Query method: `findByActiveTrue`, `findByEmailIgnoreCase`, ...
- JPQL: `ProductJpaRepository.searchCatalog`.
- Native SQL: `ProductJpaRepository.countActiveProductsInStock`.
- Phân trang: `Pageable`, `PageRequest`, `Page`.
- Sắp xếp: `Sort`.

Trang danh sách sản phẩm Client hiện sử dụng `JpaCatalogQueryService` để tìm kiếm, lọc giá/danh mục, phân trang và sắp xếp bằng JPA. Các nghiệp vụ tạo đơn, cập nhật kho, tài khoản và Admin khác vẫn dùng JDBC như trước.

## Ví dụ

```java
Pageable pageable = PageRequest.of(
    0,
    12,
    Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("id"))
);

Page<ProductEntity> page = productJpaRepository.searchCatalog(
    "laptop",
    2,
    BigDecimal.valueOf(5_000_000),
    BigDecimal.valueOf(20_000_000),
    pageable
);
```

## Kiểm thử

Chạy:

```bash
mvn -B verify
```

Kiểm tra runtime với database hiện có bằng cách khởi động Docker Compose và mở trang `/san-pham`. Không chạy `docker compose down -v` để áp dụng JPA; không cần migration database cho phần bổ sung này.
