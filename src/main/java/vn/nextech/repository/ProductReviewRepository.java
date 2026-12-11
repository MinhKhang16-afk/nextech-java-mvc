package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.nextech.model.ProductReview;
import vn.nextech.model.ReviewSummary;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
public class ProductReviewRepository {
    private final JdbcTemplate jdbc;

    public ProductReviewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean hasCompletedPurchase(long accountId, long orderId, long productId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM don_hang d " +
            "JOIN chi_tiet_don_hang ct ON ct.don_hang_id=d.don_hang_id " +
            "WHERE d.don_hang_id=? AND d.tai_khoan_id=? AND d.trang_thai='HOAN_TAT' " +
            "AND ct.san_pham_id=?",
            Integer.class, orderId, accountId, productId
        );
        return count != null && count > 0;
    }

    public Set<Long> reviewedProductIds(long orderId, long accountId) {
        return new HashSet<>(jdbc.queryForList(
            "SELECT san_pham_id FROM danh_gia_san_pham " +
            "WHERE don_hang_id=? AND tai_khoan_id=?",
            Long.class, orderId, accountId
        ));
    }

    public void insertPending(long orderId, long accountId, long productId,
                              int rating, String title, String content) {
        jdbc.update(
            "INSERT INTO danh_gia_san_pham " +
            "(don_hang_id,tai_khoan_id,san_pham_id,so_sao,tieu_de,noi_dung) " +
            "VALUES(?,?,?,?,?,?)",
            orderId, accountId, productId, rating, title, content
        );
    }

    public ReviewSummary summaryForProduct(long productId) {
        return jdbc.queryForObject(
            "SELECT COALESCE(AVG(so_sao),0) AS average_rating, COUNT(*) AS review_count " +
            "FROM danh_gia_san_pham WHERE san_pham_id=? AND trang_thai='DA_DUYET'",
            (rs, row) -> new ReviewSummary(
                rs.getDouble("average_rating"),
                rs.getLong("review_count")
            ), productId
        );
    }

    public List<ProductReview> approvedForProduct(long productId) {
        return jdbc.query(
            reviewSelect() +
            "WHERE r.san_pham_id=? AND r.trang_thai='DA_DUYET' " +
            "ORDER BY r.created_at DESC, r.danh_gia_id DESC LIMIT 50",
            this::mapReview, productId
        );
    }

    public List<ProductReview> pendingReviews() {
        return jdbc.query(
            reviewSelect() +
            "WHERE r.trang_thai='CHO_DUYET' " +
            "ORDER BY r.created_at ASC, r.danh_gia_id ASC LIMIT 300",
            this::mapReview
        );
    }

    public int moderate(long reviewId, String status, String note) {
        return jdbc.update(
            "UPDATE danh_gia_san_pham SET trang_thai=?, ghi_chu_kiem_duyet=? " +
            "WHERE danh_gia_id=? AND trang_thai='CHO_DUYET'",
            status, note, reviewId
        );
    }

    private String reviewSelect() {
        return "SELECT r.danh_gia_id,r.don_hang_id,r.san_pham_id,p.ten_san_pham," +
            "d.ma_don_hang,a.ho_ten,r.so_sao,r.tieu_de,r.noi_dung,r.trang_thai," +
            "r.ghi_chu_kiem_duyet,r.created_at " +
            "FROM danh_gia_san_pham r " +
            "JOIN san_pham p ON p.san_pham_id=r.san_pham_id " +
            "JOIN don_hang d ON d.don_hang_id=r.don_hang_id " +
            "JOIN tai_khoan a ON a.tai_khoan_id=r.tai_khoan_id ";
    }

    private ProductReview mapReview(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        return new ProductReview(
            rs.getLong("danh_gia_id"),
            rs.getLong("don_hang_id"),
            rs.getLong("san_pham_id"),
            rs.getString("ten_san_pham"),
            rs.getString("ma_don_hang"),
            rs.getString("ho_ten"),
            rs.getInt("so_sao"),
            rs.getString("tieu_de"),
            rs.getString("noi_dung"),
            rs.getString("trang_thai"),
            rs.getString("ghi_chu_kiem_duyet"),
            rs.getTimestamp("created_at").toLocalDateTime()
        );
    }
}
