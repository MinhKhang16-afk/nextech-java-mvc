-- NEXTECH after-sales finance and two-bucket inventory.
-- Additive/idempotent: does not rewrite historical saleable stock or existing requests.
SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='san_pham' AND COLUMN_NAME='so_luong_loi') = 0,
  'ALTER TABLE san_pham ADD COLUMN so_luong_loi INT NOT NULL DEFAULT 0 AFTER so_luong_ton',
  'SELECT 1'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yeu_cau_doi_tra' AND COLUMN_NAME='phan_loai_hang_tra') = 0,
  'ALTER TABLE yeu_cau_doi_tra ADD COLUMN phan_loai_hang_tra ENUM(''HANG_TOT'',''HANG_LOI'',''KHONG_NHAP_KHO'') NULL AFTER da_nhap_lai_kho',
  'SELECT 1'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yeu_cau_doi_tra' AND COLUMN_NAME='so_tien_hoan') = 0,
  'ALTER TABLE yeu_cau_doi_tra ADD COLUMN so_tien_hoan DECIMAL(12,0) NOT NULL DEFAULT 0 AFTER phan_loai_hang_tra',
  'SELECT 1'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @ddl = IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='yeu_cau_doi_tra' AND COLUMN_NAME='hoan_tien_at') = 0,
  'ALTER TABLE yeu_cau_doi_tra ADD COLUMN hoan_tien_at DATETIME NULL AFTER so_tien_hoan',
  'SELECT 1'
);
PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;

CREATE TABLE IF NOT EXISTS lich_su_kho_loi (
    lich_su_kho_loi_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    san_pham_id INT NOT NULL,
    loai_ton ENUM('HANG_LOI','BAN_DUOC') NOT NULL,
    loai_bien_dong ENUM('NHAP_LOI','GUI_XUONG','NHAN_SAU_SUA') NOT NULL,
    so_luong INT NOT NULL,
    ton_truoc INT NOT NULL,
    ton_sau INT NOT NULL,
    yeu_cau_id BIGINT NULL,
    ghi_chu VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lich_su_kho_loi_product
        FOREIGN KEY (san_pham_id) REFERENCES san_pham(san_pham_id),
    CONSTRAINT fk_lich_su_kho_loi_request
        FOREIGN KEY (yeu_cau_id) REFERENCES yeu_cau_doi_tra(yeu_cau_id),
    INDEX idx_lich_su_kho_loi_product_time (san_pham_id, created_at),
    INDEX idx_lich_su_kho_loi_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
