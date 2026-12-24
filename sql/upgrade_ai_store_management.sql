-- Additive migration for AI-managed product sales.
-- Run once on an existing database after taking a MySQL backup.
-- Original gia_ban is never overwritten; the final sale price is calculated at read time.
ALTER TABLE san_pham
    ADD COLUMN phan_tram_giam TINYINT UNSIGNED NULL AFTER gia_ban,
    ADD COLUMN sale_bat_dau DATETIME NULL AFTER phan_tram_giam,
    ADD COLUMN sale_ket_thuc DATETIME NULL AFTER sale_bat_dau;

CREATE INDEX idx_san_pham_sale_window
    ON san_pham (phan_tram_giam, sale_bat_dau, sale_ket_thuc);
