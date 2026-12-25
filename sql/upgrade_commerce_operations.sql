-- NexTech commerce operations: marketing promotions, customer return requests,
-- and automatic stock movement audit. Additive migration; does not delete store data.

CREATE TABLE IF NOT EXISTS ma_khuyen_mai (
    ma_khuyen_mai_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_code VARCHAR(40) NOT NULL,
    ten_chien_dich VARCHAR(120) NOT NULL,
    loai_giam ENUM('FIXED','PERCENT') NOT NULL,
    gia_tri_giam DECIMAL(12,0) NOT NULL,
    don_hang_toi_thieu DECIMAL(12,0) NOT NULL DEFAULT 0,
    giam_toi_da DECIMAL(12,0) NOT NULL DEFAULT 0,
    bat_dau DATETIME NOT NULL,
    ket_thuc DATETIME NOT NULL,
    gioi_han_su_dung INT NULL,
    so_lan_da_dung INT NOT NULL DEFAULT 0,
    gioi_han_moi_khach INT NOT NULL DEFAULT 1,
    trang_thai TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_ma_khuyen_mai_code (ma_code),
    INDEX idx_ma_khuyen_mai_status_date (trang_thai, bat_dau, ket_thuc)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ma_khuyen_mai_su_dung (
    su_dung_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ma_khuyen_mai_id BIGINT NOT NULL,
    don_hang_id BIGINT NOT NULL,
    tai_khoan_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_km_su_dung_campaign FOREIGN KEY (ma_khuyen_mai_id)
        REFERENCES ma_khuyen_mai(ma_khuyen_mai_id),
    CONSTRAINT fk_km_su_dung_order FOREIGN KEY (don_hang_id)
        REFERENCES don_hang(don_hang_id),
    CONSTRAINT fk_km_su_dung_account FOREIGN KEY (tai_khoan_id)
        REFERENCES tai_khoan(tai_khoan_id),
    UNIQUE KEY uq_km_su_dung_order (don_hang_id),
    INDEX idx_km_su_dung_account (ma_khuyen_mai_id, tai_khoan_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS yeu_cau_doi_tra (
    yeu_cau_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    don_hang_id BIGINT NOT NULL,
    tai_khoan_id BIGINT NOT NULL,
    san_pham_id INT NOT NULL,
    so_luong INT NOT NULL,
    loai_yeu_cau ENUM('DOI_TRA','DOI_HANG','TRA_HANG','BAO_HANH') NOT NULL,
    ly_do VARCHAR(1000) NOT NULL,
    trang_thai ENUM('CHO_DUYET','DA_DUYET','TU_CHOI','DA_NHAN_HANG','DA_HOAN_TIEN','DA_DOI_HANG','DANG_SUA_CHUA','DA_SUA_XONG','DA_TRA_KHACH','DA_BAO_HANH')
        NOT NULL DEFAULT 'CHO_DUYET',
    ghi_chu_admin VARCHAR(500) NULL,
    da_nhap_lai_kho TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_yeu_cau_order FOREIGN KEY (don_hang_id)
        REFERENCES don_hang(don_hang_id),
    CONSTRAINT fk_yeu_cau_account FOREIGN KEY (tai_khoan_id)
        REFERENCES tai_khoan(tai_khoan_id),
    CONSTRAINT fk_yeu_cau_product FOREIGN KEY (san_pham_id)
        REFERENCES san_pham(san_pham_id),
    CHECK (so_luong > 0),
    INDEX idx_yeu_cau_account_order (tai_khoan_id, don_hang_id, created_at),
    INDEX idx_yeu_cau_status (trang_thai, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS lich_su_kho (
    lich_su_kho_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    san_pham_id INT NOT NULL,
    ma_san_pham VARCHAR(30) NOT NULL,
    ten_san_pham VARCHAR(150) NOT NULL,
    loai_bien_dong ENUM('NHAP','XUAT') NOT NULL,
    so_luong INT NOT NULL,
    ton_truoc INT NOT NULL,
    ton_sau INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lich_su_kho_product FOREIGN KEY (san_pham_id)
        REFERENCES san_pham(san_pham_id),
    INDEX idx_lich_su_kho_created (created_at),
    INDEX idx_lich_su_kho_product (san_pham_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP TRIGGER IF EXISTS trg_san_pham_ton_kho_insert;
DROP TRIGGER IF EXISTS trg_san_pham_ton_kho_update;

DELIMITER $$
CREATE TRIGGER trg_san_pham_ton_kho_insert
AFTER INSERT ON san_pham
FOR EACH ROW
BEGIN
    IF NEW.so_luong_ton > 0 THEN
        INSERT INTO lich_su_kho
            (san_pham_id, ma_san_pham, ten_san_pham, loai_bien_dong,
             so_luong, ton_truoc, ton_sau)
        VALUES
            (NEW.san_pham_id, NEW.ma_san_pham, NEW.ten_san_pham, 'NHAP',
             NEW.so_luong_ton, 0, NEW.so_luong_ton);
    END IF;
END$$

CREATE TRIGGER trg_san_pham_ton_kho_update
AFTER UPDATE ON san_pham
FOR EACH ROW
BEGIN
    IF OLD.so_luong_ton <> NEW.so_luong_ton THEN
        INSERT INTO lich_su_kho
            (san_pham_id, ma_san_pham, ten_san_pham, loai_bien_dong,
             so_luong, ton_truoc, ton_sau)
        VALUES
            (NEW.san_pham_id, NEW.ma_san_pham, NEW.ten_san_pham,
             IF(NEW.so_luong_ton > OLD.so_luong_ton, 'NHAP', 'XUAT'),
             ABS(NEW.so_luong_ton - OLD.so_luong_ton),
             OLD.so_luong_ton, NEW.so_luong_ton);
    END IF;
END$$
DELIMITER ;
