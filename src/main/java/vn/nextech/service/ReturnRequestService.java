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
        if (!"DOI_TRA".equals(normalizedType) && !"BAO_HANH".equals(normalizedType))
            throw new IllegalArgumentException("Loại yêu cầu không hợp lệ.");
        String safeReason = reason == null ? "" : reason.trim();
        if (safeReason.length() < 10 || safeReason.length() > 1000)
            throw new IllegalArgumentException("Lý do cần từ 10 đến 1.000 ký tự.");

        var order = orders.lockOwnedByAccount(orderId, accountId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng."));
        if (!"HOAN_TAT".equals(order.status()))
            throw new IllegalArgumentException("Chỉ đơn hàng đã hoàn tất mới có thể gửi yêu cầu đổi trả/bảo hành.");

        if ("DOI_TRA".equals(normalizedType)) {
            LocalDateTime completedAt = orders.completedAt(orderId).orElse(order.createdAt());
            LocalDateTime returnDeadline = completedAt.plusDays(returnWindowDays);
            if (LocalDateTime.now().isAfter(returnDeadline)) {
                throw new IllegalArgumentException(
                    "Đã hết thời hạn đổi/trả " + returnWindowDays
                    + " ngày kể từ khi đơn hoàn tất. Bạn vẫn có thể gửi yêu cầu bảo hành; "
                    + "cửa hàng sẽ kiểm tra điều kiện theo phiếu bảo hành của sản phẩm."
                );
            }
        }

        int purchased = requests.purchasedQuantity(orderId, productId);
        int alreadyRequested = requests.activeRequestedQuantity(orderId, productId);
        if (purchased == 0 || quantity > purchased - alreadyRequested)
            throw new IllegalArgumentException("Số lượng yêu cầu vượt quá số lượng sản phẩm chưa gửi yêu cầu.");

        requests.create(orderId, accountId, productId, quantity, normalizedType, safeReason);
    }

    @Transactional(readOnly = true)
    public ReturnPolicy policyForOrder(long orderId, LocalDateTime fallbackOrderDate) {
        LocalDateTime completedAt = orders.completedAt(orderId).orElse(fallbackOrderDate);
        LocalDateTime returnDeadline = completedAt.plusDays(returnWindowDays);
        boolean returnEligible = !LocalDateTime.now().isAfter(returnDeadline);
        return new ReturnPolicy(completedAt, returnDeadline, returnWindowDays, returnEligible);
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

        if ("DOI_TRA".equals(r.requestType())) {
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
        if (!"DOI_TRA".equals(r.requestType()))
            throw new IllegalArgumentException("Chỉ yêu cầu đổi/trả mới được ghi nhận hoàn tiền.");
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
        if (!"DOI_TRA".equals(r.requestType()))
            throw new IllegalArgumentException("Chỉ yêu cầu đổi/trả mới được ghi nhận đổi hàng.");
        // Same-SKU replacement comes out of saleable stock; an exchange is not a new sale.
        inventory.issueExchangeReplacement(r.productId(), r.quantity());
        requests.updateStatus(id, "DA_DOI_HANG", cleanNote(note), r.restocked());
    }

    @Transactional
    public void markWarrantyCompleted(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");
        if (!"BAO_HANH".equals(r.requestType()))
            throw new IllegalArgumentException("Chỉ yêu cầu bảo hành mới được ghi nhận hoàn tất bảo hành.");
        String message = cleanNote(note);
        if (message == null || message.isBlank())
            throw new IllegalArgumentException("Hãy ghi rõ nội dung đã xử lý bảo hành.");
        requests.updateStatus(id, "DA_BAO_HANH", message, r.restocked());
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
