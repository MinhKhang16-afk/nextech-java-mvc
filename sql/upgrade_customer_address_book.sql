-- NEXTECH: Customer address book
-- Safe additive migration: creates a new table and does not modify existing orders or accounts.
CREATE TABLE IF NOT EXISTS tai_khoan_dia_chi (
    dia_chi_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tai_khoan_id BIGINT NOT NULL,
    nhan_dan VARCHAR(60) NOT NULL,
    nguoi_nhan VARCHAR(120) NOT NULL,
    so_dien_thoai VARCHAR(20) NOT NULL,
    dia_chi VARCHAR(255) NOT NULL,
    mac_dinh TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_dia_chi_tai_khoan
        FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id)
        ON DELETE CASCADE,
    INDEX idx_dia_chi_account_default (tai_khoan_id, mac_dinh, dia_chi_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
