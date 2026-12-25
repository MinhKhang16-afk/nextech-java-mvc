-- Add a distinct completed state for warranty requests.
-- Additive and safe to run more than once; preserves existing request rows.
ALTER TABLE yeu_cau_doi_tra
    MODIFY COLUMN trang_thai ENUM(
        'CHO_DUYET',
        'DA_DUYET',
        'TU_CHOI',
        'DA_NHAN_HANG',
        'DA_HOAN_TIEN',
        'DA_DOI_HANG',
        'DA_BAO_HANH'
    ) NOT NULL DEFAULT 'CHO_DUYET';
