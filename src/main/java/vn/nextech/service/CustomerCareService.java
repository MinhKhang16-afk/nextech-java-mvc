package vn.nextech.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.CustomerCareCase;
import vn.nextech.model.CustomerCareForm;
import vn.nextech.model.PurchaseItem;
import vn.nextech.repository.CustomerCareRepository;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;

@Service
public class CustomerCareService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Map<String, String> WARRANTY_TRANSITIONS = Map.of(
        "TIEP_NHAN", "DANG_CHUYEN_XUONG",
        "DANG_CHUYEN_XUONG", "DANG_SUA_CHUA",
        "DANG_SUA_CHUA", "DA_SUA_XONG",
        "DA_SUA_XONG", "CHO_KHACH_NHAN",
        "CHO_KHACH_NHAN", "DA_TRA_KHACH"
    );

    private final CustomerCareRepository cases;
    public CustomerCareService(CustomerCareRepository cases) { this.cases = cases; }

    @Transactional
    public long create(long orderId, CustomerCareForm form) {
        if (orderId <= 0 || form == null) throw new IllegalArgumentException("Đơn hàng hoặc dữ liệu phiếu không hợp lệ.");
        String type = form.getType() == null ? "" : form.getType().trim();
        if (!"DOI_HANG".equals(type) && !"TRA_HANG".equals(type) && !"BAO_HANH".equals(type))
            throw new IllegalArgumentException("Loại nghiệp vụ không hợp lệ.");
        if (form.getQuantity() < 1 || form.getQuantity() > 999)
            throw new IllegalArgumentException("Số lượng xử lý phải từ 1 đến 999.");
        String reason = form.getReason() == null ? "" : form.getReason().trim();
        if (reason.isBlank() || reason.length() > 500)
            throw new IllegalArgumentException("Vui lòng nhập lý do, tối đa 500 ký tự.");

        PurchaseItem item = cases.lockPurchaseItem(orderId, form.getProductId());
        if (!"HOAN_TAT".equals(item.orderStatus()))
            throw new IllegalArgumentException("Chỉ đơn hàng đã hoàn tất mới được lập phiếu đổi, trả hoặc bảo hành.");
        if (form.getQuantity() > item.purchasedQuantity())
            throw new IllegalArgumentException("Số lượng vượt quá số lượng đã mua.");

        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        LocalDateTime warrantyExpiry = item.purchasedAt().plusMonths(1);
        long refundAmount = 0L;
        Integer replacementProductId = null;
        String warrantyMethod = null;
        String status = "CHO_XAC_NHAN";
        String note = "Phiếu mới được lập, chờ nhân viên xác nhận.";

        if ("BAO_HANH".equals(type)) {
            if (now.isAfter(warrantyExpiry))
                throw new IllegalArgumentException("Đã quá thời hạn bảo hành 1 tháng tính từ ngày mua ban đầu.");
            if (form.getQuantity() + cases.usedWarrantyQuantity(orderId, item.productId()) > item.purchasedQuantity())
                throw new IllegalArgumentException("Số lượng bảo hành đã vượt quá số lượng mua còn đủ điều kiện.");

            warrantyMethod = warrantyMethod(item.purchasedAt(), now);
            if ("SUA_CHUA".equals(warrantyMethod)) {
                status = "TIEP_NHAN";
                note = "Đã tiếp nhận sản phẩm. Bảo hành sửa chữa tại xưởng; hạn bảo hành vẫn tính từ ngày mua ban đầu.";
            } else {
                if (!cases.decreaseStock(item.productId(), form.getQuantity()))
                    throw new IllegalArgumentException("Không đủ sản phẩm cùng loại trong kho để đổi 1–1.");
                status = "DA_HOAN_TAT";
                note = "Đã đổi sản phẩm mới 1–1. Hạn bảo hành không được tính lại, vẫn kết thúc vào ngày "
                    + warrantyExpiry.toLocalDate() + " theo đơn mua ban đầu.";
            }
        } else {
            int used = cases.usedReturnOrExchangeQuantity(orderId, item.productId());
            if (form.getQuantity() + used > item.purchasedQuantity())
                throw new IllegalArgumentException("Số lượng đổi/trả vượt quá số lượng sản phẩm chưa được xử lý trong đơn.");
            if ("TRA_HANG".equals(type)) {
                refundAmount = Math.multiplyExact(item.unitPrice(), form.getQuantity());
                note = "Đã lập phiếu trả hàng. Chờ xác nhận hoàn tiền.";
            } else {
                replacementProductId = form.getReplacementProductId();
                if (replacementProductId == null || replacementProductId <= 0 || replacementProductId == item.productId())
                    throw new IllegalArgumentException("Vui lòng chọn sản phẩm thay thế khác sản phẩm ban đầu.");
                note = "Đã lập phiếu đổi hàng. Chờ xác nhận tồn kho và bàn giao sản phẩm thay thế.";
            }
        }

        return cases.insert(orderId, item.productId(), type, warrantyMethod, form.getQuantity(),
            replacementProductId, refundAmount, form.isRestockReturnedProduct(), reason, status,
            item.purchasedAt(), "BAO_HANH".equals(type) ? warrantyExpiry : null, note);
    }

    @Transactional
    public void confirmReturnOrExchange(long caseId) {
        CustomerCareCase item = cases.lockById(caseId);
        if (!"CHO_XAC_NHAN".equals(item.status()))
            throw new IllegalArgumentException("Phiếu này không còn ở trạng thái chờ xác nhận.");
        if ("TRA_HANG".equals(item.type())) {
            if (item.restockReturnedProduct()) cases.increaseStock(item.productId(), item.quantity());
            cases.updateStatus(caseId, "DA_HOAN_TAT",
                "Đã xác nhận trả hàng và ghi nhận hoàn " + item.refundAmount()
                    + " VND. Doanh thu thuần được giảm đúng số tiền hoàn.");
            return;
        }
        if ("DOI_HANG".equals(item.type())) {
            if (item.replacementProductId() == null
                    || !cases.decreaseStock(item.replacementProductId(), item.quantity()))
                throw new IllegalArgumentException("Sản phẩm thay thế không còn đủ tồn kho. Phiếu vẫn được giữ để xử lý lại.");
            if (item.restockReturnedProduct()) cases.increaseStock(item.productId(), item.quantity());
            cases.updateStatus(caseId, "DA_HOAN_TAT",
                "Đã xác nhận đổi hàng. Doanh thu và tổng tiền đơn ban đầu không thay đổi.");
            return;
        }
        throw new IllegalArgumentException("Chỉ phiếu đổi hàng hoặc trả hàng mới cần xác nhận tại bước này.");
    }

    @Transactional
    public void advanceWarranty(long caseId, String requestedStatus) {
        CustomerCareCase item = cases.lockById(caseId);
        if (!"BAO_HANH".equals(item.type()) || !"SUA_CHUA".equals(item.warrantyMethod()))
            throw new IllegalArgumentException("Phiếu này không thuộc quy trình bảo hành sửa chữa.");
        String expected = WARRANTY_TRANSITIONS.get(item.status());
        if (expected == null || !expected.equals(requestedStatus))
            throw new IllegalArgumentException("Không thể chuyển trạng thái bảo hành theo bước này.");
        String note = switch (requestedStatus) {
            case "DANG_CHUYEN_XUONG" -> "Sản phẩm đã được bàn giao để chuyển về xưởng sửa chữa.";
            case "DANG_SUA_CHUA" -> "Xưởng đã tiếp nhận và đang kiểm tra, sửa chữa sản phẩm.";
            case "DA_SUA_XONG" -> "Xưởng xác nhận đã sửa chữa xong sản phẩm.";
            case "CHO_KHACH_NHAN" -> "Sản phẩm đã sửa xong và đang chờ khách đến nhận.";
            case "DA_TRA_KHACH" -> "Đã bàn giao sản phẩm sau sửa chữa lại cho khách hàng.";
            default -> "Đã cập nhật trạng thái bảo hành.";
        };
        cases.updateStatus(caseId, requestedStatus, note);
    }

    public static LocalDateTime warrantyExpiry(LocalDateTime originalPurchaseAt) {
        return originalPurchaseAt.plusMonths(1);
    }

    public static String warrantyMethod(LocalDateTime originalPurchaseAt, LocalDateTime now) {
        return now.isAfter(originalPurchaseAt.plusDays(5)) ? "SUA_CHUA" : "DOI_1_1";
    }
}
