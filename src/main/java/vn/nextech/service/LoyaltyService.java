package vn.nextech.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.CustomerVoucher;
import vn.nextech.model.LoyaltyReward;
import vn.nextech.model.LoyaltyTransaction;
import vn.nextech.model.LoyaltyWallet;
import vn.nextech.repository.LoyaltyRepository;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LoyaltyService {
    private static final long VND_PER_POINT = 1_000L;
    private final LoyaltyRepository repository;
    private final SecureRandom random = new SecureRandom();

    public LoyaltyService(LoyaltyRepository repository) {
        this.repository = repository;
    }

    public LoyaltyWallet wallet(long accountId) {
        if (accountId <= 0) throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        for (int attempt = 0; attempt < 3; attempt++) {
            var existing = repository.findWallet(accountId);
            if (existing.isPresent()) return existing.get();
            String memberCode = "NX" + UUID.randomUUID().toString()
                .replace("-", "").substring(0, 20).toUpperCase(Locale.ROOT);
            repository.insertWallet(accountId, memberCode);
        }
        return repository.findWallet(accountId).orElseThrow(
            () -> new IllegalStateException("Không thể khởi tạo ví điểm thưởng.")
        );
    }

    public List<LoyaltyTransaction> transactions(long accountId) {
        return repository.transactions(accountId);
    }

    public List<LoyaltyReward> rewards() {
        return repository.activeRewards();
    }

    public List<CustomerVoucher> vouchers(long accountId) {
        return repository.vouchers(accountId);
    }

    public List<CustomerVoucher> availableVouchers(long accountId) {
        return repository.availableVouchers(accountId);
    }

    @Transactional
    public long awardCompletedOrder(long accountId, long orderId, long amount) {
        if (accountId <= 0 || orderId <= 0 || amount < VND_PER_POINT) return 0;
        long points = amount / VND_PER_POINT;
        wallet(accountId);
        repository.lockWallet(accountId).orElseThrow(
            () -> new IllegalStateException("Không tìm thấy ví điểm thưởng.")
        );
        try {
            repository.insertTransaction(accountId, "DON_HANG_ONLINE", points,
                "Tích điểm từ đơn hàng online #" + orderId, null, orderId);
        } catch (DuplicateKeyException duplicate) {
            return 0;
        }
        repository.addPoints(accountId, points);
        return points;
    }

    @Transactional
    public long awardAtStore(String rawMemberCode, String rawInvoiceCode,
                             long amount, String description) {
        String memberCode = normalizeMemberCode(rawMemberCode);
        String invoiceCode = rawInvoiceCode == null ? "" : rawInvoiceCode.trim().toUpperCase(Locale.ROOT);
        if (!invoiceCode.matches("[A-Z0-9_-]{4,60}")) {
            throw new IllegalArgumentException("Mã hóa đơn phải có 4–60 ký tự chữ, số, dấu gạch ngang hoặc gạch dưới.");
        }
        if (amount < VND_PER_POINT || amount > 1_000_000_000_000L) {
            throw new IllegalArgumentException("Giá trị hóa đơn phải từ 1.000₫ đến 1.000.000.000.000₫.");
        }
        LoyaltyWallet wallet = repository.lockWalletByMemberCode(memberCode)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã thành viên NEXTECH này."));
        long points = amount / VND_PER_POINT;
        String note = description == null || description.isBlank()
            ? "Tích điểm mua hàng tại cửa hàng" : description.trim();
        if (note.length() > 200) note = note.substring(0, 200);
        try {
            repository.insertTransaction(wallet.accountId(), "MUA_TAI_CUA_HANG",
                points, note, invoiceCode, null);
        } catch (DuplicateKeyException duplicate) {
            throw new IllegalArgumentException("Mã hóa đơn này đã được dùng để tích điểm trước đó.");
        }
        repository.addPoints(wallet.accountId(), points);
        return points;
    }

    @Transactional
    public String redeemReward(long accountId, long rewardId) {
        if (accountId <= 0 || rewardId <= 0) {
            throw new IllegalArgumentException("Thông tin đổi thưởng không hợp lệ.");
        }
        LoyaltyReward reward = repository.findActiveReward(rewardId)
            .orElseThrow(() -> new IllegalArgumentException("Ưu đãi không còn khả dụng."));
        wallet(accountId);
        LoyaltyWallet current = repository.lockWallet(accountId).orElseThrow(
            () -> new IllegalStateException("Không tìm thấy ví điểm thưởng.")
        );
        if (current.points() < reward.pointsCost()) {
            throw new IllegalArgumentException("Bạn chưa đủ điểm để đổi voucher này.");
        }
        if (repository.deductPoints(accountId, reward.pointsCost()) != 1) {
            throw new IllegalArgumentException("Số dư điểm vừa thay đổi. Vui lòng thử lại.");
        }
        String code = newVoucherCode();
        LocalDateTime now = LocalDateTime.now();
        repository.insertCustomerVoucher(accountId, reward.id(), code,
            Timestamp.valueOf(now), Timestamp.valueOf(now.plusDays(reward.validDays())));
        repository.insertTransaction(accountId, "DOI_VOUCHER", -reward.pointsCost(),
            "Đổi " + reward.title() + " · mã " + code, null, null);
        return code;
    }

    @Transactional
    public long discountForVoucher(long accountId, String rawCode, long subtotal) {
        if (rawCode == null || rawCode.isBlank()) return 0;
        if (accountId <= 0) {
            throw new IllegalArgumentException("Bạn cần đăng nhập để sử dụng voucher thành viên.");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        CustomerVoucher voucher = repository.findAvailableVoucherForUpdate(accountId, code)
            .orElseThrow(() -> new IllegalArgumentException("Voucher không tồn tại, đã sử dụng hoặc đã hết hạn."));
        if (subtotal < voucher.minimumOrderAmount()) {
            throw new IllegalArgumentException("Voucher yêu cầu đơn hàng tối thiểu " +
                String.format("%,d", voucher.minimumOrderAmount()) + "₫.");
        }
        return Math.min(voucher.discountAmount(), subtotal);
    }

    @Transactional
    public void consumeVoucher(long accountId, String rawCode, long orderId) {
        if (rawCode == null || rawCode.isBlank()) return;
        if (accountId <= 0) throw new IllegalArgumentException("Bạn cần đăng nhập để sử dụng voucher thành viên.");
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        if (repository.useVoucher(accountId, code, orderId) != 1) {
            throw new IllegalArgumentException("Voucher vừa được sử dụng ở giao dịch khác. Vui lòng kiểm tra lại.");
        }
    }

    private String normalizeMemberCode(String value) {
        String code = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        String prefix = "NEXTECH-MEMBER:";
        if (code.startsWith(prefix)) code = code.substring(prefix.length()).trim();
        if (!code.matches("NX[A-F0-9]{20}")) {
            throw new IllegalArgumentException("Mã QR không đúng định dạng NEXTECH MEMBER.");
        }
        return code;
    }

    private String newVoucherCode() {
        byte[] bytes = new byte[6];
        random.nextBytes(bytes);
        StringBuilder result = new StringBuilder("NXV-");
        for (byte b : bytes) result.append(String.format("%02X", b));
        return result.toString();
    }
}
