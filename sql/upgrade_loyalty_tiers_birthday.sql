-- NEXTECH membership tiers and birthday rewards.
-- Additive migration: does not alter or delete existing members, orders, points or vouchers.
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS nextech_loyalty_qualifying_spend (
  spend_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  tai_khoan_id BIGINT NOT NULL,
  nguon VARCHAR(24) NOT NULL,
  ma_hoa_don VARCHAR(60) NULL,
  don_hang_id BIGINT NULL,
  gia_tri_hop_le DECIMAL(14,0) NOT NULL,
  hang_tai_thoi_diem VARCHAR(12) NOT NULL,
  diem_da_cong BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_nextech_spend_account
    FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE,
  CONSTRAINT fk_nextech_spend_order
    FOREIGN KEY (don_hang_id) REFERENCES don_hang(don_hang_id) ON DELETE SET NULL,
  UNIQUE KEY uq_nextech_spend_invoice (ma_hoa_don),
  UNIQUE KEY uq_nextech_spend_order (don_hang_id),
  INDEX idx_nextech_spend_window (tai_khoan_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nextech_loyalty_tier_reward_rules (
  reward_id BIGINT NOT NULL PRIMARY KEY,
  tier_code VARCHAR(12) NOT NULL,
  birthday_only TINYINT(1) NOT NULL DEFAULT 0,
  CONSTRAINT fk_nextech_tier_reward
    FOREIGN KEY (reward_id) REFERENCES nextech_loyalty_rewards(reward_id) ON DELETE CASCADE,
  INDEX idx_nextech_tier_reward (tier_code, birthday_only)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS nextech_loyalty_birthday_issues (
  tai_khoan_id BIGINT NOT NULL,
  reward_year INT NOT NULL,
  ma_voucher VARCHAR(40) NOT NULL UNIQUE,
  issued_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (tai_khoan_id, reward_year),
  CONSTRAINT fk_nextech_birthday_account
    FOREIGN KEY (tai_khoan_id) REFERENCES tai_khoan(tai_khoan_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tier-exclusive redeemable rewards. Earlier NEX10K/NEX30K/NEX80K remain available to every tier.
INSERT IGNORE INTO nextech_loyalty_rewards
(ma_chien_dich, ten_uu_dai, mo_ta, diem_can, gia_tri_giam, don_hang_toi_thieu, so_ngay_hieu_luc, trang_thai)
VALUES
('NEX-GOLD-50K', 'Voucher Gold giảm 50.000₫', 'Ưu đãi riêng cho thành viên Gold và Diamond · đơn từ 799.000₫', 1800, 50000, 799000, 30, 1),
('NEX-DIAMOND-150K', 'Voucher Diamond giảm 150.000₫', 'Ưu đãi riêng cho thành viên Diamond · đơn từ 2.000.000₫', 4000, 150000, 2000000, 30, 1),
('NEX-BDAY-SILVER', 'Quà sinh nhật Silver giảm 20.000₫', 'Voucher sinh nhật dành cho thành viên Silver · đơn từ 299.000₫', 0, 20000, 299000, 30, 1),
('NEX-BDAY-GOLD', 'Quà sinh nhật Gold giảm 50.000₫', 'Voucher sinh nhật dành cho thành viên Gold · đơn từ 699.000₫', 0, 50000, 699000, 30, 1),
('NEX-BDAY-DIAMOND', 'Quà sinh nhật Diamond giảm 100.000₫', 'Voucher sinh nhật dành cho thành viên Diamond · đơn từ 1.200.000₫', 0, 100000, 1200000, 30, 1);

-- Baseline reward redemption stays open to all tiers.
INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'SILVER', 0
FROM nextech_loyalty_rewards
WHERE ma_chien_dich IN ('NEX10K','NEX30K','NEX80K');

INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'GOLD', 0
FROM nextech_loyalty_rewards
WHERE ma_chien_dich='NEX-GOLD-50K';

INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'DIAMOND', 0
FROM nextech_loyalty_rewards
WHERE ma_chien_dich='NEX-DIAMOND-150K';

INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'SILVER', 1
FROM nextech_loyalty_rewards
WHERE ma_chien_dich='NEX-BDAY-SILVER';

INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'GOLD', 1
FROM nextech_loyalty_rewards
WHERE ma_chien_dich='NEX-BDAY-GOLD';

INSERT IGNORE INTO nextech_loyalty_tier_reward_rules (reward_id, tier_code, birthday_only)
SELECT reward_id, 'DIAMOND', 1
FROM nextech_loyalty_rewards
WHERE ma_chien_dich='NEX-BDAY-DIAMOND';
