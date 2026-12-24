package vn.nextech.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.ReturnRequest;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.ReturnRequestRepository;

import java.util.List;

@Service
public class ReturnRequestService {
    private final ReturnRequestRepository requests;
    private final OrderRepository orders;

    public ReturnRequestService(ReturnRequestRepository requests, OrderRepository orders) {
        this.requests = requests;
        this.orders = orders;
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

        int purchased = requests.purchasedQuantity(orderId, productId);
        int alreadyRequested = requests.activeRequestedQuantity(orderId, productId);
        if (purchased == 0 || quantity > purchased - alreadyRequested)
            throw new IllegalArgumentException("Số lượng yêu cầu vượt quá số lượng sản phẩm chưa gửi yêu cầu.");

        requests.create(orderId, accountId, productId, quantity, normalizedType, safeReason);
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
    public void confirmReceived(long id, boolean restock, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_DUYET");
        if (restock) requests.restockProduct(r.productId(), r.quantity());
        requests.updateStatus(id, "DA_NHAN_HANG", cleanNote(note), restock);
    }

    @Transactional
    public void markRefunded(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");
        if (r.requestType().equals("BAO_HANH"))
            throw new IllegalArgumentException("Yêu cầu bảo hành không được kết thúc bằng trạng thái hoàn tiền.");
        requests.updateStatus(id, "DA_HOAN_TIEN", cleanNote(note), r.restocked());
    }

    @Transactional
    public void markExchanged(long id, String note) {
        ReturnRequest r = locked(id);
        requireStatus(r, "DA_NHAN_HANG");
        requests.updateStatus(id, "DA_DOI_HANG", cleanNote(note), r.restocked());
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
