package vn.nextech.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.ReturnRequest;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.ReturnRequestRepository;

import java.util.List;
import java.time.LocalDateTime;
import vn.nextech.model.ReturnPolicy;

@Service
public class ReturnRequestService {
    private final ReturnRequestRepository requests;
    private final OrderRepository orders;
    private final InventoryManagementService inventory;
    private final int returnWindowDays;

    public ReturnRequestService(
            ReturnRequestRepository requests,
            OrderRepository orders,
            InventoryManagementService inventory,
            @Value("${app.after-sales.return-window-days:5}") int returnWindowDays) {
        if (returnWindowDays < 1 || returnWindowDays > 30)
            throw new IllegalArgumentException("RETURN_WINDOW_DAYS phải từ 1 đến 30.");
        this.requests = requests;
        this.orders = orders;
        this.inventory = inventory;
        this.returnWindowDays = returnWindowDays;
    }

    @Transactional
    public void request(long orderId, long accountId, int productId,
                        int quantity, String type, String reason) {
        if (orderId <= 0 || accountId <= 0 || productId <= 0)
            throw new IllegalArgumentException("Thông tin đơn hàng không hợp lệ.");
        if (quantity < 1 || quantity > 999)
            throw new IllegalArgumentException("Số lượng yêu cầu không hợp lệ.");
        String normalizedType = type == null ? "" : type.trim().toUpperCase(java.util.Locale.ROOT);
        if (!"DOI_HANG".equals(normalizedType) && !"TRA_HANG".equals(normalizedType)
                && !"BAO_HANH".equals(normalizedType) && !"DOI_TRA".equals(normalizedType)) {
            throw new IllegalArgumentException("Loại yêu cầu không hợp lệ.");
        }
        String safeReason = reason == null ? "" : reason.trim();
        if (safeReason.length() < 10 || safeReason.length() > 1000)
            throw new IllegalArgumentException("Lý do cần từ 10 đến 1.000 ký tự.");

        var order = orders.lockOwnedByAccount(orderId, accountId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng."));
        if (!"HOAN_TAT".equals(order.status()))
            throw new IllegalArgumentException("Chỉ đơn hàng đã hoàn tất mới có thể gửi yêu cầu đổi trả/bảo hành.");

        LocalDateTime purchaseAt = order.createdAt();
        LocalDateTime now = LocalDateTime.now();
        if ("DOI_HANG".equals(normalizedType) || "TRA_HANG".equals(normalizedType)
                || "DOI_TRA".equals(normalizedType)) {
            if (now.isAfter(purchaseAt.plusDays(returnWindowDays))) {
                throw new IllegalArgumentException(
                    "Đã hết thời hạn đổi hàng/trả hàng " + returnWindowDays
                    + " ngày kể từ ngày mua. Sản phẩm lỗi vẫn có thể gửi bảo hành trong 1 tháng."
                );
            }
        } else if ("BAO_HANH".equals(normalizedType) && now.isAfter(purchaseAt.plusMonths(1))) {
            throw new IllegalArgumentException("Đã hết thời hạn bảo hành 1 tháng kể từ ngày mua sản phẩm.");
        }

        int purchased = requests.purchasedQuantity(orderId, productId);
        int alreadyRequested = requests.activeRequestedQuantity(orderId, productId);
        if (purchased == 0 || quantity > purchased - alreadyRequested)
            throw new IllegalArgumentException("Số lượng yêu cầu vượt quá số lượng sản phẩm chưa gửi yêu cầu.");

        requests.create(orderId, accountId, productId, quantity, normalizedType, safeReason);
    }

    @Transactional(readOnly = true)
    public ReturnPolicy policyForOrder(LocalDateTime purchaseAt) {
        LocalDateTime exchangeDeadline = purchaseAt.plusDays(returnWindowDays);
        LocalDateTime returnDeadline = exchangeDeadline;
        LocalDateTime warrantyDeadline = purchaseAt.plusMonths(1);
        LocalDateTime now = LocalDateTime.now();
        return new ReturnPolicy(
            purchaseAt, exchangeDeadline, returnDeadline, warrantyDeadline,
            returnWindowDays, 1,
            !now.isAfter(exchangeDeadline),
            !now.isAfter(returnDeadline),
            !now.isAfter(warrantyDeadline)
        );
    }

    @Transactional(readOnly = true)
    public int remainingRequestQuantity(long orderId, int productId) {
        int purchased = requests.purchasedQuantity(orderId, productId);
        int alreadyRequested = requests.activeRequestedQuantity(orderId, productId);
        return Math.max(0, purchased - alreadyRequested);
    }

    @Transactional(readOnly = true)
    public List<ReturnRequest> byOrder(long orderId, long accountId) {
        return requests.findByOrderAndAccount(orderId, accountId);
    }

    @Transactional(readOnly = true)
    public List<ReturnRequest> allAdmin() {
        return requests.findAllAdmin();
    }

    /**
     * A warranty request submitted within the first five days is entitled to
     * a one-for-one replacement. Use the request timestamp, not the later
     * warehouse-receipt timestamp, so shipping delays cannot remove eligibility.
     */
    @Transactional(readOnly = true)
    public boolean warrantyOneToOneEligible(ReturnRequest request) {
        if (request == null || !"BAO_HANH".equals(request.requestType())
                || request.createdAt() == null) {
            return false;
        }
        LocalDateTime purchaseAt = orders.get(request.orderId()).createdAt();
        return !request.createdAt().isAfter(purchaseAt.plusDays(returnWindowDays));
    }

    @Transactional
    public void approve(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "CHO_DUYET");
        requests.updateStatus(id, "DA_DUYET", cleanNote(note), false);
    }

    @Transactional
    public void reject(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "CHO_DUYET");
        String message = cleanNote(note);
        if (message == null || message.isBlank())
            throw new IllegalArgumentException("Hãy ghi rõ lý do từ chối.");
        requests.updateStatus(id, "TU_CHOI", message, false);
    }

    @Transactional
    public void confirmReceived(long id, String stockDisposition, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_DUYET");
        String disposition = stockDisposition == null ? "" : stockDisposition.trim().toUpperCase(java.util.Locale.ROOT);
        boolean restocked = false;

        if ("DOI_HANG".equals(r.requestType()) || "TRA_HANG".equals(r.requestType())
                || "DOI_TRA".equals(r.requestType())) {
            if ("HANG_LOI".equals(disposition)) {
                inventory.receiveDefectiveReturn(r.productId(), r.quantity(), r.id(), note);
            } else if ("HANG_TOT".equals(disposition)) {
                inventory.restock(r.productId(), r.quantity());
                restocked = true;
            } else {
                throw new IllegalArgumentException("Hãy phân loại hàng đổi/trả là hàng lỗi hoặc hàng còn tốt.");
            }
        } else if ("BAO_HANH".equals(r.requestType())) {
            if (!"KHONG_NHAP_KHO".equals(disposition)) {
                throw new IllegalArgumentException("Sản phẩm bảo hành là tài sản của khách, không nhập vào tồn kho cửa hàng.");
            }
        } else {
            throw new IllegalArgumentException("Loại yêu cầu không hợp lệ.");
        }

        requests.updateReceived(id, cleanNote(note), disposition, restocked);
    }

    @Transactional
    public long markRefunded(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");
        if (!"TRA_HANG".equals(r.requestType()) && !"DOI_TRA".equals(r.requestType()))
            throw new IllegalArgumentException("Chỉ yêu cầu trả hàng mới được ghi nhận hoàn tiền.");
        long amount = requests.calculateRefundAmount(id);
        if (amount <= 0) {
            throw new IllegalArgumentException("Không xác định được số tiền hoàn hoặc đơn hàng đã được hoàn đủ tiền.");
        }
        requests.updateRefunded(id, cleanNote(note), amount);
        return amount;
    }

    @Transactional
    public void markExchanged(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");

        boolean warrantyOneToOne = "BAO_HANH".equals(r.requestType());
        if (!warrantyOneToOne
                && !"DOI_HANG".equals(r.requestType())
                && !"DOI_TRA".equals(r.requestType())) {
            throw new IllegalArgumentException("Chỉ yêu cầu đổi hàng hoặc bảo hành trong 5 ngày đầu mới được đổi 1–1.");
        }
        if (warrantyOneToOne && !warrantyOneToOneEligible(r)) {
            throw new IllegalArgumentException(
                "Yêu cầu bảo hành được gửi sau 5 ngày đầu. Sản phẩm cần chuyển xưởng sửa chữa."
            );
        }

        // Same-SKU replacement comes out of saleable stock; an exchange is not a new sale.
        inventory.issueExchangeReplacement(r.productId(), r.quantity());
        String adminNote = cleanNote(note);
        if (warrantyOneToOne && (adminNote == null || adminNote.isBlank())) {
            adminNote = "Đã đổi bảo hành 1–1 trong 5 ngày đầu. Hạn bảo hành vẫn tính từ ngày mua ban đầu.";
        }
        requests.updateStatus(id, "DA_DOI_HANG", adminNote, r.restocked());
    }

    @Transactional
    public void sendWarrantyToWorkshop(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");
        requireWarranty(r);
        if (warrantyOneToOneEligible(r)) {
            throw new IllegalArgumentException(
                "Yêu cầu được gửi trong 5 ngày đầu nên phải xử lý bảo hành 1 đổi 1, không chuyển xưởng."
            );
        }
        requests.updateStatus(id, "DANG_SUA_CHUA",
            requiredNote(note, "Hãy ghi mã phiếu gửi xưởng hoặc tình trạng bàn giao."), false);
    }

    @Transactional
    public void markWarrantyRepaired(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DANG_SUA_CHUA");
        requireWarranty(r);
        requests.updateStatus(id, "DA_SUA_XONG", requiredNote(note, "Hãy ghi kết quả sửa chữa và kiểm tra."), false);
    }

    @Transactional
    public void returnWarrantyToCustomer(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_SUA_XONG");
        requireWarranty(r);
        requests.updateStatus(id, "DA_TRA_KHACH", requiredNote(note, "Hãy ghi xác nhận bàn giao lại sản phẩm cho khách."), false);
    }

    private void requireWarranty(ReturnRequest request) {
        if (!"BAO_HANH".equals(request.requestType()))
            throw new IllegalArgumentException("Chỉ yêu cầu bảo hành mới có quy trình gửi xưởng.");
    }

    private String requiredNote(String note, String error) {
        String value = cleanNote(note);
        if (value == null || value.isBlank()) throw new IllegalArgumentException(error);
        return value;
    }

    private ReturnRequest locked(long id) {
        if (id <= 0) throw new IllegalArgumentException("Yêu cầu không hợp lệ.");
        return requests.lockById(id)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy yêu cầu đổi trả."));
    }

    private void requireStatus(ReturnRequest request, String expected) {
        if (!expected.equals(request.status()))
            throw new IllegalArgumentException("Yêu cầu không ở trạng thái phù hợp để thực hiện thao tác này.");
    }

    private String cleanNote(String note) {
        if (note == null || note.isBlank()) return null;
        String value = note.trim();
        if (value.length() > 500)
            throw new IllegalArgumentException("Ghi chú quản trị tối đa 500 ký tự.");
        return value;
    }
}
