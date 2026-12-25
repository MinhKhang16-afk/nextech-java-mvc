-- NEXTECH: Đổi hàng, trả hàng và bảo hành khách hàng.
-- Chạy MỘT LẦN sau khi đã sao lưu database.
-- Script chỉ tạo bảng mới, không xóa hoặc sửa dữ liệu đơn hàng hiện có.

CREATE TABLE IF NOT EXISTS nextech_customer_care_cases (
    case_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    don_hang_id BIGINT NOT NULL,
    san_pham_id INT NOT NULL,
    loai ENUM('DOI_HANG','TRA_HANG','BAO_HANH') NOT NULL,
    hinh_thuc_bao_hanh ENUM('DOI_1_1','SUA_CHUA') NULL,
    so_luong INT NOT NULL DEFAULT 1,
    san_pham_doi_id INT NULL,
    so_tien_hoan DECIMAL(12,0) NOT NULL DEFAULT 0,
    thu_hoi_vao_kho TINYINT(1) NOT NULL DEFAULT 0,
    ly_do VARCHAR(500) NOT NULL,
    trang_thai ENUM(
        'CHO_XAC_NHAN','DA_HOAN_TAT','TIEP_NHAN','DANG_CHUYEN_XUONG',
        'DANG_SUA_CHUA','DA_SUA_XONG','CHO_KHACH_NHAN','DA_TRA_KHACH','TU_CHOI'
    ) NOT NULL,
    ngay_mua_goc DATETIME NOT NULL,
    ngay_het_han_bao_hanh DATETIME NULL,
    ghi_chu_xu_ly VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_care_order FOREIGN KEY (don_hang_id)
        REFERENCES don_hang(don_hang_id) ON DELETE RESTRICT,
    CONSTRAINT fk_care_product FOREIGN KEY (san_pham_id)
        REFERENCES san_pham(san_pham_id) ON DELETE RESTRICT,
    CONSTRAINT fk_care_replacement_product FOREIGN KEY (san_pham_doi_id)
        REFERENCES san_pham(san_pham_id) ON DELETE RESTRICT,
    CONSTRAINT chk_care_quantity CHECK (so_luong > 0),
    CONSTRAINT chk_care_refund CHECK (so_tien_hoan >= 0),
    INDEX idx_care_order_created (don_hang_id, created_at),
    INDEX idx_care_type_status (loai, trang_thai),
    INDEX idx_care_product (san_pham_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Doanh thu tính theo ngày mua gốc của đơn hàng.
-- Chỉ phiếu trả hàng DA_HOAN_TAT mới làm giảm doanh thu thuần.
-- Phiếu đổi hàng và bảo hành không được tính thành doanh thu mới.
