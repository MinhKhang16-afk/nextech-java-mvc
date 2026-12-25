package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;
import vn.nextech.model.CustomerCareCase;
import vn.nextech.model.ProductOption;
import vn.nextech.model.PurchaseItem;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Repository
public class CustomerCareRepository {
    private final JdbcTemplate jdbc;

    public CustomerCareRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final String CASE_SELECT =
        "SELECT c.*, dh.ma_don_hang, dh.ten_nguoi_nhan, dh.sdt_nguoi_nhan, " +
        "sp.ten_san_pham, sp_doi.ten_san_pham AS ten_san_pham_doi " +
        "FROM nextech_customer_care_cases c " +
        "JOIN don_hang dh ON dh.don_hang_id=c.don_hang_id " +
        "JOIN san_pham sp ON sp.san_pham_id=c.san_pham_id " +
        "LEFT JOIN san_pham sp_doi ON sp_doi.san_pham_id=c.san_pham_doi_id ";

    private static final RowMapper<CustomerCareCase> CASE_MAPPER = (rs, row) -> {
        Timestamp warrantyExpiry = rs.getTimestamp("ngay_het_han_bao_hanh");
        Timestamp created = rs.getTimestamp("created_at");
        Timestamp updated = rs.getTimestamp("updated_at");
        Object replacementId = rs.getObject("san_pham_doi_id");
        return new CustomerCareCase(
            rs.getLong("case_id"), rs.getLong("don_hang_id"), rs.getString("ma_don_hang"),
            rs.getString("ten_nguoi_nhan"), rs.getString("sdt_nguoi_nhan"),
            rs.getInt("san_pham_id"), rs.getString("ten_san_pham"), rs.getString("loai"),
            rs.getString("hinh_thuc_bao_hanh"), rs.getInt("so_luong"),
            replacementId == null ? null : ((Number) replacementId).intValue(),
            rs.getString("ten_san_pham_doi"), rs.getLong("so_tien_hoan"),
            rs.getBoolean("thu_hoi_vao_kho"), rs.getString("ly_do"), rs.getString("trang_thai"),
            rs.getTimestamp("ngay_mua_goc").toLocalDateTime(),
            warrantyExpiry == null ? null : warrantyExpiry.toLocalDateTime(),
            rs.getString("ghi_chu_xu_ly"),
            created == null ? null : created.toLocalDateTime(),
            updated == null ? null : updated.toLocalDateTime()
        );
    };

    public java.time.LocalDateTime currentDateTime() {
        return jdbc.queryForObject(
            "SELECT CURRENT_TIMESTAMP",
            (rs, row) -> rs.getTimestamp(1).toLocalDateTime()
        );
    }

    public List<CustomerCareCase> findAll() {
        return jdbc.query(CASE_SELECT + "ORDER BY c.created_at DESC, c.case_id DESC", CASE_MAPPER);
    }

    public List<CustomerCareCase> findByOrder(long orderId) {
        return jdbc.query(CASE_SELECT + "WHERE c.don_hang_id=? ORDER BY c.created_at DESC, c.case_id DESC",
            CASE_MAPPER, orderId);
    }

    public Optional<CustomerCareCase> findById(long id) {
        return jdbc.query(CASE_SELECT + "WHERE c.case_id=?", CASE_MAPPER, id).stream().findFirst();
    }

    public CustomerCareCase lockById(long id) {
        return jdbc.query(CASE_SELECT + "WHERE c.case_id=? FOR UPDATE", CASE_MAPPER, id)
            .stream().findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy phiếu xử lý."));
    }

    public PurchaseItem lockPurchaseItem(long orderId, int productId) {
        return jdbc.query(
            "SELECT dh.don_hang_id, dh.ma_don_hang, dh.trang_thai, dh.thoi_gian_dat, " +
            "ct.san_pham_id, ct.ten_san_pham, ct.so_luong, ct.don_gia " +
            "FROM don_hang dh JOIN chi_tiet_don_hang ct ON ct.don_hang_id=dh.don_hang_id " +
            "WHERE dh.don_hang_id=? AND ct.san_pham_id=? FOR UPDATE",
            (rs, row) -> new PurchaseItem(
                rs.getLong("don_hang_id"), rs.getString("ma_don_hang"), rs.getString("trang_thai"),
                rs.getTimestamp("thoi_gian_dat").toLocalDateTime(), rs.getInt("san_pham_id"),
                rs.getString("ten_san_pham"), rs.getInt("so_luong"), rs.getLong("don_gia")
            ), orderId, productId
        ).stream().findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không thuộc đơn hàng đã chọn."));
    }

    public int usedReturnOrExchangeQuantity(long orderId, int productId) {
        Integer value = jdbc.queryForObject(
            "SELECT COALESCE(SUM(so_luong),0) FROM nextech_customer_care_cases " +
            "WHERE don_hang_id=? AND san_pham_id=? " +
            "AND loai IN ('DOI_HANG','TRA_HANG') AND trang_thai<>'TU_CHOI'",
            Integer.class, orderId, productId);
        return value == null ? 0 : value;
    }

    public int usedWarrantyQuantity(long orderId, int productId) {
        Integer value = jdbc.queryForObject(
            "SELECT COALESCE(SUM(so_luong),0) FROM nextech_customer_care_cases " +
            "WHERE don_hang_id=? AND san_pham_id=? AND loai='BAO_HANH' AND trang_thai<>'TU_CHOI'",
            Integer.class, orderId, productId);
        return value == null ? 0 : value;
    }

    public List<ProductOption> activeProductsInStock() {
        return jdbc.query(
            "SELECT san_pham_id, ma_san_pham, ten_san_pham, gia_ban, so_luong_ton " +
            "FROM san_pham WHERE trang_thai=1 AND so_luong_ton>0 ORDER BY ten_san_pham",
            (rs, row) -> new ProductOption(rs.getInt("san_pham_id"), rs.getString("ma_san_pham"),
                rs.getString("ten_san_pham"), rs.getLong("gia_ban"), rs.getInt("so_luong_ton")));
    }

    public long insert(long orderId, int productId, String type, String warrantyMethod,
            int quantity, Integer replacementProductId, long refundAmount,
            boolean restockReturnedProduct, String reason, String status,
            java.time.LocalDateTime purchasedAt, java.time.LocalDateTime warrantyExpiresAt,
            String processingNote) {
        KeyHolder holder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO nextech_customer_care_cases " +
                "(don_hang_id,san_pham_id,loai,hinh_thuc_bao_hanh,so_luong,san_pham_doi_id," +
                "so_tien_hoan,thu_hoi_vao_kho,ly_do,trang_thai,ngay_mua_goc," +
                "ngay_het_han_bao_hanh,ghi_chu_xu_ly) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, orderId);
            ps.setInt(2, productId);
            ps.setString(3, type);
            ps.setString(4, warrantyMethod);
            ps.setInt(5, quantity);
            if (replacementProductId == null) ps.setNull(6, java.sql.Types.INTEGER);
            else ps.setInt(6, replacementProductId);
            ps.setLong(7, refundAmount);
            ps.setBoolean(8, restockReturnedProduct);
            ps.setString(9, reason);
            ps.setString(10, status);
            ps.setTimestamp(11, Timestamp.valueOf(purchasedAt));
            if (warrantyExpiresAt == null) ps.setNull(12, java.sql.Types.TIMESTAMP);
            else ps.setTimestamp(12, Timestamp.valueOf(warrantyExpiresAt));
            ps.setString(13, processingNote);
            return ps;
        }, holder);
        return Objects.requireNonNull(holder.getKey()).longValue();
    }

    public boolean decreaseStock(int productId, int quantity) {
        return jdbc.update("UPDATE san_pham SET so_luong_ton=so_luong_ton-? " +
            "WHERE san_pham_id=? AND trang_thai=1 AND so_luong_ton>=?", quantity, productId, quantity) == 1;
    }

    public void increaseStock(int productId, int quantity) {
        jdbc.update("UPDATE san_pham SET so_luong_ton=so_luong_ton+? WHERE san_pham_id=?",
            quantity, productId);
    }

    public void updateStatus(long caseId, String status, String note) {
        jdbc.update("UPDATE nextech_customer_care_cases SET trang_thai=?, ghi_chu_xu_ly=?, " +
            "updated_at=CURRENT_TIMESTAMP WHERE case_id=?", status, note, caseId);
    }
}
