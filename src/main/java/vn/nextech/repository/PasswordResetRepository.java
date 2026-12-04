package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PasswordResetRepository {
    private final JdbcTemplate jdbc;

    public PasswordResetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int countRecentRequests(long accountId) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM tai_khoan_password_reset " +
            "WHERE tai_khoan_id=? AND created_at >= DATE_SUB(NOW(), INTERVAL 1 HOUR)",
            Integer.class, accountId
        );
        return count == null ? 0 : count;
    }

    public void invalidateOutstanding(long accountId) {
        jdbc.update(
            "UPDATE tai_khoan_password_reset SET used_at=NOW() " +
            "WHERE tai_khoan_id=? AND used_at IS NULL",
            accountId
        );
    }

    public void insert(long accountId, String tokenHash) {
        jdbc.update(
            "INSERT INTO tai_khoan_password_reset(tai_khoan_id,token_hash,expires_at) " +
            "VALUES(?,?,DATE_ADD(NOW(), INTERVAL 30 MINUTE))",
            accountId, tokenHash
        );
    }

    public int consumeAndUpdatePassword(String tokenHash, String passwordHash) {
        // Lock the matching, unexpired token and its active account in the current transaction.
        var targets = jdbc.query(
            "SELECT r.reset_id, r.tai_khoan_id " +
            "FROM tai_khoan_password_reset r " +
            "JOIN tai_khoan a ON a.tai_khoan_id=r.tai_khoan_id " +
            "WHERE r.token_hash=? AND r.used_at IS NULL " +
            "AND r.expires_at>NOW() AND a.trang_thai=1 " +
            "LIMIT 1 FOR UPDATE",
            (rs, rowNum) -> new ResetTarget(rs.getLong("reset_id"), rs.getLong("tai_khoan_id")),
            tokenHash
        );
        if (targets.isEmpty()) {
            return 0;
        }

        ResetTarget target = targets.get(0);

        // Consume exactly the selected token.
        int consumed = jdbc.update(
            "UPDATE tai_khoan_password_reset " +
            "SET used_at=NOW() " +
            "WHERE reset_id=? AND used_at IS NULL AND expires_at>NOW()",
            target.resetId()
        );
        if (consumed != 1) {
            return 0;
        }

        // Update only the matching active account. Both updates participate in
        // PasswordResetService.resetPassword's @Transactional boundary.
        int passwordUpdated = jdbc.update(
            "UPDATE tai_khoan SET mat_khau_hash=? " +
            "WHERE tai_khoan_id=? AND trang_thai=1",
            passwordHash, target.accountId()
        );
        if (passwordUpdated != 1) {
            throw new IllegalStateException("Không thể cập nhật mật khẩu cho tài khoản của token đặt lại.");
        }
        return 1;
    }

    private record ResetTarget(long resetId, long accountId) { }
}