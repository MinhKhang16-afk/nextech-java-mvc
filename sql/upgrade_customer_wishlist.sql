-- NEXTECH: Customer wishlist
-- Additive migration only. Existing products, accounts and orders are not modified.
CREATE TABLE IF NOT EXISTS tai_khoan_yeu_thich (
    tai_khoan_id BIGINT NOT NULL,
    san_pham_id INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (tai_khoan_id, san_pham_id),
    CONSTRAINT fk_yeu_thich_tai_khoan
        FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_yeu_thich_san_pham
        FOREIGN KEY (san_pham_id) REFERENCES san_pham(san_pham_id)
        ON DELETE CASCADE,
    INDEX idx_yeu_thich_created (tai_khoan_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
