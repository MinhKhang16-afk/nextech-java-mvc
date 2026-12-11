-- NEXTECH Member Rewards: additive migration for an existing database.
-- Back up the database before applying this migration.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nextech_loyalty_wallet (
  tai_khoan_id BIGINT NOT NULL PRIMARY KEY,
  ma_thanh_vien VARCHAR(32) NOT NULL UNIQUE,
  so_diem BIGINT NOT NULL DEFAULT 0,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_nextech_loyalty_wallet_account
    FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nextech_loyalty_rewards (
  reward_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  ma_chien_dich VARCHAR(40) NOT NULL UNIQUE,
  ten_uu_dai VARCHAR(120) NOT NULL,
  mo_ta VARCHAR(255) NOT NULL,
  diem_can BIGINT NOT NULL,
  gia_tri_giam DECIMAL(12,0) NOT NULL,
  don_hang_toi_thieu DECIMAL(12,0) NOT NULL DEFAULT 0,
  so_ngay_hieu_luc INT NOT NULL DEFAULT 30,
  trang_thai TINYINT(1) NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_nextech_reward_active (trang_thai, diem_can)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nextech_customer_vouchers (
  customer_voucher_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tai_khoan_id BIGINT NOT NULL,
  reward_id BIGINT NOT NULL,
  ma_voucher VARCHAR(40) NOT NULL UNIQUE,
  acquired_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at DATETIME NOT NULL,
  used_at DATETIME NULL,
  used_order_id BIGINT NULL,
  CONSTRAINT fk_nextech_customer_voucher_account
    FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE,
  CONSTRAINT fk_nextech_customer_voucher_reward
    FOREIGN KEY (reward_id) REFERENCES nextech_loyalty_rewards(reward_id),
  CONSTRAINT fk_nextech_customer_voucher_order
    FOREIGN KEY (used_order_id) REFERENCES don_hang(don_hang_id) ON DELETE SET NULL,
  UNIQUE KEY uq_nextech_voucher_order (used_order_id),
  INDEX idx_nextech_customer_voucher_owner (tai_khoan_id, expires_at, used_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nextech_loyalty_transactions (
  transaction_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tai_khoan_id BIGINT NOT NULL,
  loai_giao_dich VARCHAR(40) NOT NULL,
  diem BIGINT NOT NULL,
  mo_ta VARCHAR(255) NOT NULL,
  ma_hoa_don VARCHAR(60) NULL,
  don_hang_id BIGINT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_nextech_loyalty_tx_account
    FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE,
  CONSTRAINT fk_nextech_loyalty_tx_order
    FOREIGN KEY (don_hang_id) REFERENCES don_hang(don_hang_id) ON DELETE SET NULL,
  UNIQUE KEY uq_nextech_loyalty_invoice (ma_hoa_don),
  UNIQUE KEY uq_nextech_loyalty_order (don_hang_id),
  INDEX idx_nextech_loyalty_tx_owner (tai_khoan_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO nextech_loyalty_rewards
(ma_chien_dich, ten_uu_dai, mo_ta, diem_can, gia_tri_giam, don_hang_toi_thieu, so_ngay_hieu_luc, trang_thai)
VALUES
('NEX10K', 'Voucher giảm 10.000₫', 'Áp dụng cho đơn hàng từ 199.000₫', 500, 10000, 199000, 30, 1),
('NEX30K', 'Voucher giảm 30.000₫', 'Áp dụng cho đơn hàng từ 499.000₫', 1200, 30000, 499000, 30, 1),
('NEX80K', 'Voucher giảm 80.000₫', 'Áp dụng cho đơn hàng từ 999.000₫', 3000, 80000, 999000, 30, 1);
