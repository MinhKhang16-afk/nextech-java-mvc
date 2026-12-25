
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
        return switch (stockDisposition == null ? "" : stockDisposition) {
            case "HANG_LOI" -> "Kho hàng lỗi";
            case "HANG_TOT" -> "Kho bán được";
            case "KHONG_NHAP_KHO" -> "Thiết bị bảo hành của khách";
            default -> "Chưa phân loại";
        };
    }

    public String requestTypeLabel() {
        return switch (requestType == null ? "" : requestType) {
            case "DOI_HANG" -> "Đổi hàng 1 đổi 1";
            case "TRA_HANG" -> "Trả hàng hoàn tiền";
            case "BAO_HANH" -> "Bảo hành 1 tháng";
            case "DOI_TRA" -> "Đổi / trả cũ";
            default -> "Yêu cầu khác";
        };
    }

    public String statusLabel() {
        return switch (status == null ? "" : status) {
            case "CHO_DUYET" -> "Chờ duyệt";
            case "DA_DUYET" -> "Đã duyệt – chờ nhận sản phẩm";
            case "DA_NHAN_HANG" -> "Đã nhận sản phẩm";
            case "DA_HOAN_TIEN" -> "Đã hoàn tiền";
            case "DA_DOI_HANG" -> "Đã đổi hàng";
            case "DANG_SUA_CHUA" -> "Đang sửa tại xưởng";
            case "DA_SUA_XONG" -> "Đã sửa xong – chờ trả khách";
            case "DA_TRA_KHACH" -> "Đã trả khách";
            case "DA_BAO_HANH" -> "Đã bảo hành cũ";
            case "TU_CHOI" -> "Từ chối";
            default -> status == null || status.isBlank() ? "Không xác định" : status;
        };
    }
}
