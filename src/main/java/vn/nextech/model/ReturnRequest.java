
package vn.nextech.model;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;

public record ReturnRequest(
    long id, long orderId, String orderCode, long accountId,
    int productId, String productName, int quantity,
    String requestType, String reason, String status,
    String adminNote, boolean restocked, LocalDateTime createdAt, LocalDateTime updatedAt,
    String stockDisposition, long refundAmount, LocalDateTime refundAt
) {
    public boolean suggestedDefective() {
        String source = (reason == null ? "" : reason.toLowerCase(Locale.ROOT)).replace('đ', 'd');
        String normalized = Normalizer.normalize(source, Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "");
        return normalized.contains("loi")
            || normalized.contains("hong")
            || normalized.contains("khong dung duoc")
            || normalized.contains("khong hoat dong")
            || normalized.contains("khong su dung duoc")
            || normalized.contains("khong len nguon")
            || normalized.contains("khong sac duoc")
            || normalized.contains("vo man hinh")
            || normalized.contains("chap dien");
    }

    public String stockDispositionLabel() {
        return "HANG_LOI".equals(stockDisposition) ? "Kho hàng lỗi"
            : ("HANG_TOT".equals(stockDisposition) ? "Kho bán được"
            : ("KHONG_NHAP_KHO".equals(stockDisposition) ? "Thiết bị bảo hành của khách" : "Chưa phân loại"));
    }
}
