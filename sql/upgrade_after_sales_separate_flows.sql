-- Separate one-for-one exchange, refund return and one-month workshop warranty.
-- Existing enum values are retained so historical rows remain readable.
ALTER TABLE yeu_cau_doi_tra
    MODIFY COLUMN loai_yeu_cau ENUM('DOI_TRA','DOI_HANG','TRA_HANG','BAO_HANH') NOT NULL;

ALTER TABLE yeu_cau_doi_tra
    MODIFY COLUMN trang_thai ENUM(
        'CHO_DUYET','DA_DUYET','TU_CHOI','DA_NHAN_HANG',
        'DA_HOAN_TIEN','DA_DOI_HANG','DANG_SUA_CHUA','DA_SUA_XONG','DA_TRA_KHACH','DA_BAO_HANH'
    ) NOT NULL DEFAULT 'CHO_DUYET';
