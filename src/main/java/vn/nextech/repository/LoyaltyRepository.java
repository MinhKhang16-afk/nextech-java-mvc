package vn.nextech.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import vn.nextech.model.CustomerVoucher;
import vn.nextech.model.LoyaltyReward;
import vn.nextech.model.LoyaltyTransaction;
import vn.nextech.model.LoyaltyWallet;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public class LoyaltyRepository {
    private final JdbcTemplate jdbc;

    public LoyaltyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final RowMapper<LoyaltyWallet> WALLET = (rs, n) ->
        new LoyaltyWallet(rs.getLong("tai_khoan_id"), rs.getString("ma_thanh_vien"),
            rs.getLong("so_diem"));

    private static final RowMapper<LoyaltyReward> REWARD = (rs, n) ->
        new LoyaltyReward(rs.getLong("reward_id"), rs.getString("ma_chien_dich"),
            rs.getString("ten_uu_dai"), rs.getString("mo_ta"), rs.getLong("diem_can"),
            rs.getLong("gia_tri_giam"), rs.getLong("don_hang_toi_thieu"),
            rs.getInt("so_ngay_hieu_luc"), rs.getString("tier_code"));

    private static final RowMapper<CustomerVoucher> CUSTOMER_VOUCHER = (rs, n) -> {
        Timestamp usedAt = rs.getTimestamp("used_at");
        long usedOrder = rs.getLong("used_order_id");
        Long usedOrderId = rs.wasNull() ? null : usedOrder;
        return new CustomerVoucher(
            rs.getLong("customer_voucher_id"), rs.getString("ma_voucher"),
            rs.getString("ten_uu_dai"), rs.getString("mo_ta"),
            rs.getLong("gia_tri_giam"), rs.getLong("don_hang_toi_thieu"),
            rs.getTimestamp("acquired_at").toLocalDateTime(),
            rs.getTimestamp("expires_at").toLocalDateTime(),
            usedAt == null ? null : usedAt.toLocalDateTime(),
            usedOrderId, rs.getBoolean("is_available")
        );
    };

    private static final RowMapper<LoyaltyTransaction> TRANSACTION = (rs, n) -> {
        long order = rs.getLong("don_hang_id");
        Long orderId = rs.wasNull() ? null : order;
        return new LoyaltyTransaction(
            rs.getLong("transaction_id"), rs.getString("loai_giao_dich"),
            rs.getLong("diem"), rs.getString("mo_ta"), rs.getString("ma_hoa_don"),
            orderId, rs.getTimestamp("created_at").toLocalDateTime()
        );
    };

    public Optional<LoyaltyWallet> findWallet(long accountId) {
        return jdbc.query("SELECT * FROM nextech_loyalty_wallet WHERE tai_khoan_id=?",
            WALLET, accountId).stream().findFirst();
    }

    public Optional<LoyaltyWallet> lockWallet(long accountId) {
        return jdbc.query("SELECT * FROM nextech_loyalty_wallet WHERE tai_khoan_id=? FOR UPDATE",
            WALLET, accountId).stream().findFirst();
    }

    public Optional<LoyaltyWallet> lockWalletByMemberCode(String memberCode) {
        return jdbc.query("SELECT * FROM nextech_loyalty_wallet WHERE ma_thanh_vien=? FOR UPDATE",
            WALLET, memberCode).stream().findFirst();
    }

    public int insertWallet(long accountId, String memberCode) {
        return jdbc.update(
            "INSERT IGNORE INTO nextech_loyalty_wallet(tai_khoan_id,ma_thanh_vien) VALUES(?,?)",
            accountId, memberCode
        );
    }

    public List<LoyaltyTransaction> transactions(long accountId) {
        return jdbc.query(
            "SELECT * FROM nextech_loyalty_transactions WHERE tai_khoan_id=? " +
            "ORDER BY created_at DESC, transaction_id DESC LIMIT 100",
            TRANSACTION, accountId
        );
    }

    public List<LoyaltyReward> activeRewardsForTier(String tierCode) {
        return jdbc.query(
            "SELECT r.*, tr.tier_code FROM nextech_loyalty_rewards r " +
            "JOIN nextech_loyalty_tier_reward_rules tr ON tr.reward_id=r.reward_id " +
            "WHERE r.trang_thai=1 AND tr.birthday_only=0 " +
            "AND CASE tr.tier_code WHEN 'SILVER' THEN 1 WHEN 'GOLD' THEN 2 ELSE 3 END " +
            "<= CASE ? WHEN 'SILVER' THEN 1 WHEN 'GOLD' THEN 2 ELSE 3 END " +
            "ORDER BY r.diem_can, r.gia_tri_giam",
            REWARD, tierCode
        );
    }

    public Optional<LoyaltyReward> findActiveRewardForTier(long rewardId, String tierCode) {
        return jdbc.query(
            "SELECT r.*, tr.tier_code FROM nextech_loyalty_rewards r " +
            "JOIN nextech_loyalty_tier_reward_rules tr ON tr.reward_id=r.reward_id " +
            "WHERE r.reward_id=? AND r.trang_thai=1 AND tr.birthday_only=0 " +
            "AND CASE tr.tier_code WHEN 'SILVER' THEN 1 WHEN 'GOLD' THEN 2 ELSE 3 END " +
            "<= CASE ? WHEN 'SILVER' THEN 1 WHEN 'GOLD' THEN 2 ELSE 3 END",
            REWARD, rewardId, tierCode
        ).stream().findFirst();
    }

    public Optional<LoyaltyReward> findBirthdayReward(String tierCode) {
        return jdbc.query(
            "SELECT r.*, tr.tier_code FROM nextech_loyalty_rewards r " +
            "JOIN nextech_loyalty_tier_reward_rules tr ON tr.reward_id=r.reward_id " +
            "WHERE r.trang_thai=1 AND tr.birthday_only=1 AND tr.tier_code=? LIMIT 1",
            REWARD, tierCode
        ).stream().findFirst();
    }

    public long qualifyingSpendSince(long accountId, Timestamp from) {
        Long value = jdbc.queryForObject(
            "SELECT COALESCE(SUM(gia_tri_hop_le),0) FROM nextech_loyalty_qualifying_spend " +
            "WHERE tai_khoan_id=? AND created_at>=?",
            Long.class, accountId, from
        );
        return value == null ? 0L : value;
    }

    public void insertQualifyingSpend(long accountId, String source, String invoiceCode,
                                      Long orderId, long amount, String tierCode, long points) {
        jdbc.update(
            "INSERT INTO nextech_loyalty_qualifying_spend " +
            "(tai_khoan_id,nguon,ma_hoa_don,don_hang_id,gia_tri_hop_le,hang_tai_thoi_diem,diem_da_cong) " +
            "VALUES(?,?,?,?,?,?,?)",
            accountId, source, invoiceCode, orderId, amount, tierCode, points
        );
    }

    public boolean hasBirthdayIssue(long accountId, int year) {
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM nextech_loyalty_birthday_issues WHERE tai_khoan_id=? AND reward_year=?",
            Integer.class, accountId, year
        );
        return count != null && count > 0;
    }

    public void insertBirthdayIssue(long accountId, int year, String voucherCode) {
        jdbc.update(
            "INSERT INTO nextech_loyalty_birthday_issues(tai_khoan_id,reward_year,ma_voucher) VALUES(?,?,?)",
            accountId, year, voucherCode
        );
    }

    private String voucherSelect() {
        return "SELECT cv.customer_voucher_id, cv.ma_voucher, r.ten_uu_dai, r.mo_ta, " +
            "r.gia_tri_giam, r.don_hang_toi_thieu, cv.acquired_at, cv.expires_at, " +
            "cv.used_at, cv.used_order_id, " +
            "(cv.used_at IS NULL AND cv.expires_at > NOW()) AS is_available " +
            "FROM nextech_customer_vouchers cv " +
            "JOIN nextech_loyalty_rewards r ON r.reward_id=cv.reward_id ";
    }

    public List<CustomerVoucher> vouchers(long accountId) {
        return jdbc.query(voucherSelect() +
            "WHERE cv.tai_khoan_id=? ORDER BY cv.acquired_at DESC, cv.customer_voucher_id DESC",
            CUSTOMER_VOUCHER, accountId);
    }

    public List<CustomerVoucher> availableVouchers(long accountId) {
        return jdbc.query(voucherSelect() +
            "WHERE cv.tai_khoan_id=? AND cv.used_at IS NULL AND cv.expires_at>NOW() " +
            "ORDER BY cv.expires_at, cv.customer_voucher_id",
            CUSTOMER_VOUCHER, accountId);
    }

    public Optional<CustomerVoucher> findAvailableVoucherForUpdate(long accountId, String code) {
        return jdbc.query(voucherSelect() +
            "WHERE cv.tai_khoan_id=? AND cv.ma_voucher=? AND cv.used_at IS NULL " +
            "AND cv.expires_at>NOW() FOR UPDATE",
            CUSTOMER_VOUCHER, accountId, code).stream().findFirst();
    }

    public void insertTransaction(long accountId, String type, long points,
                                  String description, String invoiceCode, Long orderId) {
        jdbc.update(
            "INSERT INTO nextech_loyalty_transactions " +
            "(tai_khoan_id,loai_giao_dich,diem,mo_ta,ma_hoa_don,don_hang_id) VALUES(?,?,?,?,?,?)",
            accountId, type, points, description, invoiceCode, orderId
        );
    }

    public int addPoints(long accountId, long points) {
        return jdbc.update(
            "UPDATE nextech_loyalty_wallet SET so_diem=so_diem+? WHERE tai_khoan_id=?",
            points, accountId
        );
    }

    public int deductPoints(long accountId, long points) {
        return jdbc.update(
            "UPDATE nextech_loyalty_wallet SET so_diem=so_diem-? " +
            "WHERE tai_khoan_id=? AND so_diem>=?",
            points, accountId, points
        );
    }

    public void insertCustomerVoucher(long accountId, long rewardId, String code,
                                      Timestamp acquiredAt, Timestamp expiresAt) {
        jdbc.update(
            "INSERT INTO nextech_customer_vouchers " +
            "(tai_khoan_id,reward_id,ma_voucher,acquired_at,expires_at) VALUES(?,?,?,?,?)",
            accountId, rewardId, code, acquiredAt, expiresAt
        );
    }

    public int useVoucher(long accountId, String code, long orderId) {
        return jdbc.update(
            "UPDATE nextech_customer_vouchers SET used_at=NOW(),used_order_id=? " +
            "WHERE tai_khoan_id=? AND ma_voucher=? AND used_at IS NULL AND expires_at>NOW()",
            orderId, accountId, code
        );
    }
}
