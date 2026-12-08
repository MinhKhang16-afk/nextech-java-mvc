package vn.nextech.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.CustomerVoucher;
import vn.nextech.model.LoyaltyReward;
import vn.nextech.model.LoyaltyTier;
import vn.nextech.model.LoyaltyTierStatus;
import vn.nextech.model.LoyaltyTransaction;
import vn.nextech.model.LoyaltyWallet;
import vn.nextech.repository.LoyaltyRepository;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.ZoneId;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LoyaltyService {
    private static final long VND_PER_POINT = 1_000L;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int BIRTHDAY_GRACE_DAYS = 7;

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

    public LoyaltyTierStatus tierStatus(long accountId) {
        if (accountId <= 0) throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        long annualSpend = repository.qualifyingSpendSince(
            accountId, Timestamp.valueOf(rollingWindowStart())
        );
        LoyaltyTier tier = LoyaltyTier.forAnnualSpend(annualSpend);
        LoyaltyTier next = tier.nextTier();

        if (next == null) {
            return new LoyaltyTierStatus(
                tier.name(), tier.displayName(), annualSpend,
                tier.pointsMultiplierPercent(), null, tier.nextThreshold(),
                0, 100
            );
        }

        long remaining = Math.max(0, next.minimumSpend() - annualSpend);
        int progress = (int) Math.min(100,
            Math.floorDiv(Math.multiplyExact(Math.min(annualSpend, next.minimumSpend()), 100L),
                next.minimumSpend()));
        return new LoyaltyTierStatus(
            tier.name(), tier.displayName(), annualSpend,
            tier.pointsMultiplierPercent(), next.displayName(),
            next.minimumSpend(), remaining, progress
        );
    }

    public List<LoyaltyTransaction> transactions(long accountId) {
        return repository.transactions(accountId);
    }

    public List<LoyaltyReward> rewardsForMember(long accountId) {
        LoyaltyTierStatus status = tierStatus(accountId);
        return repository.activeRewardsForTier(status.code());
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
        if (amount > 1_000_000_000_000L) {
            throw new IllegalArgumentException("Giá trị đơn hàng vượt giới hạn tích điểm.");
        }

        wallet(accountId);
        repository.lockWallet(accountId).orElseThrow(
            () -> new IllegalStateException("Không tìm thấy ví điểm thưởng.")
        );

        LoyaltyTier tierAtPurchase = tierForAccount(accountId);
        long points = calculatePoints(amount, tierAtPurchase);
        try {
            repository.insertTransaction(accountId, "DON_HANG_ONLINE", points,
                "Tích điểm đơn hàng online #" + orderId + " · hạng " +
                    tierAtPurchase.displayName() + " · x" +
                    multiplierLabel(tierAtPurchase),
                null, orderId);
        } catch (DuplicateKeyException duplicate) {
            return 0; // One online order can earn points only once.
        }

        repository.insertQualifyingSpend(accountId, "DON_HANG_ONLINE", null,
            orderId, amount, tierAtPurchase.name(), points);
        repository.addPoints(accountId, points);
        return points;
    }

    @Transactional
    public long awardAtStore(String rawMemberCode, String rawInvoiceCode,
                             long amount, String description) {
        String memberCode = normalizeMemberCode(rawMemberCode);
        String invoiceCode = rawInvoiceCode == null ? "" : rawInvoiceCode.trim().toUpperCase(Locale.ROOT);
        if (!invoiceCode.matches("[A-Z0-9_-]{4,60}")) {
            throw new IllegalArgumentException("Mã hóa đơn phải có 4–60 ký tự chữ, số, dấu gạch ngang hoặc dấu gạch dưới.");
        }
        if (amount < VND_PER_POINT || amount > 1_000_000_000_000L) {
            throw new IllegalArgumentException("Giá trị hóa đơn phải từ 1.000₫ đến 1.000.000.000.000₫.");
        }

        LoyaltyWallet memberWallet = repository.lockWalletByMemberCode(memberCode)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã thành viên NEXTECH này."));
        LoyaltyTier tierAtPurchase = tierForAccount(memberWallet.accountId());
        long points = calculatePoints(amount, tierAtPurchase);

        String note = description == null || description.isBlank()
            ? "Tích điểm mua hàng tại cửa hàng" : description.trim();
        if (note.length() > 150) note = note.substring(0, 150);
        note += " · hạng " + tierAtPurchase.displayName() + " · x" + multiplierLabel(tierAtPurchase);

        try {
            repository.insertTransaction(memberWallet.accountId(), "MUA_TAI_CUA_HANG",
                points, note, invoiceCode, null);
        } catch (DuplicateKeyException duplicate) {
            throw new IllegalArgumentException("Mã hóa đơn này đã được dùng để tích điểm trước đó.");
        }

        repository.insertQualifyingSpend(memberWallet.accountId(), "MUA_TAI_CUA_HANG",
            invoiceCode, null, amount, tierAtPurchase.name(), points);
        repository.addPoints(memberWallet.accountId(), points);
        return points;
    }

    @Transactional
    public boolean issueBirthdayVoucherIfEligible(long accountId, LocalDate birthDate) {
        if (accountId <= 0 || birthDate == null) return false;

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        LocalDate birthday = birthdayInYear(birthDate, today.getYear());
        if (today.isBefore(birthday) || today.isAfter(birthday.plusDays(BIRTHDAY_GRACE_DAYS))) {
            return false;
        }

        wallet(accountId);
        repository.lockWallet(accountId).orElseThrow(
            () -> new IllegalStateException("Không tìm thấy ví điểm thưởng.")
        );

        int year = today.getYear();
        if (repository.hasBirthdayIssue(accountId, year)) return false;

        LoyaltyTier tier = tierForAccount(accountId);
        LoyaltyReward birthdayReward = repository.findBirthdayReward(tier.name())
            .orElseThrow(() -> new IllegalStateException("Chưa cấu hình voucher sinh nhật cho hạng " + tier.displayName() + "."));

        String code = newVoucherCode();
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        repository.insertCustomerVoucher(accountId, birthdayReward.id(), code,
            Timestamp.valueOf(now), Timestamp.valueOf(now.plusDays(birthdayReward.validDays())));
        repository.insertBirthdayIssue(accountId, year, code);
        repository.insertTransaction(accountId, "QUA_SINH_NHAT", 0,
            "Tặng voucher sinh nhật hạng " + tier.displayName() + " · mã " + code,
            null, null);
        return true;
    }

    @Transactional
    public String redeemReward(long accountId, long rewardId) {
        if (accountId <= 0 || rewardId <= 0) {
            throw new IllegalArgumentException("Thông tin đổi thưởng không hợp lệ.");
        }

        LoyaltyTier currentTier = tierForAccount(accountId);
        LoyaltyReward reward = repository.findActiveRewardForTier(rewardId, currentTier.name())
            .orElseThrow(() -> new IllegalArgumentException(
                "Ưu đãi này không khả dụng với hạng thành viên hiện tại."
            ));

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
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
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

    private LoyaltyTier tierForAccount(long accountId) {
        long annualSpend = repository.qualifyingSpendSince(
            accountId, Timestamp.valueOf(rollingWindowStart())
        );
        return LoyaltyTier.forAnnualSpend(annualSpend);
    }

    private LocalDateTime rollingWindowStart() {
        return LocalDateTime.now(BUSINESS_ZONE).minusDays(365);
    }

    private static long calculatePoints(long amount, LoyaltyTier tier) {
        return Math.max(1L,
            Math.multiplyExact(amount, (long) tier.pointsMultiplierPercent()) /
                (VND_PER_POINT * 100L));
    }

    private static String multiplierLabel(LoyaltyTier tier) {
        int percent = tier.pointsMultiplierPercent();
        return percent % 100 == 0
            ? Integer.toString(percent / 100)
            : String.format(Locale.ROOT, "%.2f", percent / 100.0).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static LocalDate birthdayInYear(LocalDate birthDate, int year) {
        if (birthDate.getMonth() == Month.FEBRUARY && birthDate.getDayOfMonth() == 29
                && !Year.isLeap(year)) {
            return LocalDate.of(year, Month.FEBRUARY, 28);
        }
        return birthDate.withYear(year);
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
