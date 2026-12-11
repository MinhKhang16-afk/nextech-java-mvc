-- NexTech: reviews from verified customers only.
-- Additive migration. Existing order, customer, product and account data are preserved.
CREATE TABLE IF NOT EXISTS danh_gia_san_pham (
    danh_gia_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    don_hang_id BIGINT NOT NULL,
    tai_khoan_id BIGINT NOT NULL,
    san_pham_id INT NOT NULL,
    so_sao TINYINT NOT NULL,
    tieu_de VARCHAR(120) NOT NULL,
    noi_dung VARCHAR(2000) NOT NULL,
    trang_thai ENUM('CHO_DUYET', 'DA_DUYET', 'TU_CHOI') NOT NULL DEFAULT 'CHO_DUYET',
    ghi_chu_kiem_duyet VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_danh_gia_don_hang FOREIGN KEY (don_hang_id)
        REFERENCES don_hang(don_hang_id) ON DELETE CASCADE,
    CONSTRAINT fk_danh_gia_tai_khoan FOREIGN KEY (tai_khoan_id)
        REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE,
    CONSTRAINT fk_danh_gia_san_pham FOREIGN KEY (san_pham_id)
        REFERENCES san_pham(san_pham_id) ON DELETE CASCADE,
    CONSTRAINT chk_danh_gia_so_sao CHECK (so_sao BETWEEN 1 AND 5),
    UNIQUE KEY uq_danh_gia_don_hang_san_pham (don_hang_id, san_pham_id),
    INDEX idx_danh_gia_san_pham_trang_thai (san_pham_id, trang_thai, created_at),
    INDEX idx_danh_gia_trang_thai_time (trang_thai, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
