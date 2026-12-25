package vn.nextech.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReturnRequestDisplayTest {

    private ReturnRequest request(String requestType, String status) {
        return request(requestType, status, null);
    }

    private ReturnRequest request(String requestType, String status, String stockDisposition) {
        return new ReturnRequest(
            1L, 10L, "DH-10", 20L,
            5, "NEXTECH Phone", 1,
            requestType, "Sản phẩm bị lỗi.", status,
            null, false,
            LocalDateTime.of(2026, 12, 1, 10, 0),
            LocalDateTime.of(2026, 12, 1, 10, 0),
            stockDisposition, 0L, null
        );
    }

    @Test
    void mapsAllAfterSalesRequestTypesToVietnameseLabels() {
        assertEquals("Đổi hàng 1 đổi 1", request("DOI_HANG", "CHO_DUYET").requestTypeLabel());
        assertEquals("Trả hàng hoàn tiền", request("TRA_HANG", "CHO_DUYET").requestTypeLabel());
        assertEquals("Bảo hành 1 tháng", request("BAO_HANH", "CHO_DUYET").requestTypeLabel());
        assertEquals("Đổi / trả cũ", request("DOI_TRA", "CHO_DUYET").requestTypeLabel());
        assertEquals("Yêu cầu khác", request("UNKNOWN", "CHO_DUYET").requestTypeLabel());
    }

    @Test
    void mapsAllAfterSalesStatusesToVietnameseLabels() {
        assertEquals("Chờ duyệt", request("DOI_HANG", "CHO_DUYET").statusLabel());
        assertEquals("Đã duyệt – chờ nhận sản phẩm", request("DOI_HANG", "DA_DUYET").statusLabel());
        assertEquals("Đã nhận sản phẩm", request("DOI_HANG", "DA_NHAN_HANG").statusLabel());
        assertEquals("Đã hoàn tiền", request("TRA_HANG", "DA_HOAN_TIEN").statusLabel());
        assertEquals("Đã đổi hàng", request("DOI_HANG", "DA_DOI_HANG").statusLabel());
        assertEquals("Đang sửa tại xưởng", request("BAO_HANH", "DANG_SUA_CHUA").statusLabel());
        assertEquals("Đã sửa xong – chờ trả khách", request("BAO_HANH", "DA_SUA_XONG").statusLabel());
        assertEquals("Đã trả khách", request("BAO_HANH", "DA_TRA_KHACH").statusLabel());
        assertEquals("Đã bảo hành cũ", request("BAO_HANH", "DA_BAO_HANH").statusLabel());
        assertEquals("Từ chối", request("DOI_HANG", "TU_CHOI").statusLabel());
        assertEquals("UNRECOGNIZED_STATUS", request("DOI_HANG", "UNRECOGNIZED_STATUS").statusLabel());
    }

    @Test
    void unknownOrNullRequestTypesHaveSafeFallbackLabels() {
        assertEquals("Yêu cầu khác", request(null, "CHO_DUYET").requestTypeLabel());
    }

    @Test
    void nullStatusHasSafeFallbackLabel() {
        assertEquals("Không xác định", request("DOI_HANG", null).statusLabel());
    }

    @Test
    void blankStatusHasSafeFallbackLabel() {
        assertEquals("Không xác định", request("DOI_HANG", "").statusLabel());
    }

    @Test
    void adminTemplateUsesModelLabelsInsteadOfNestedTernaryExpressions() throws Exception {
        String template = Files.readString(
            Path.of("src/main/resources/templates/admin/returns.html")
        );

        assertTrue(template.contains("th:text=\"${r.requestTypeLabel()}\""));
        assertTrue(template.contains("th:text=\"${r.statusLabel()}\""));
        assertFalse(template.contains("r.status() == 'CHO_DUYET' ?"));
        assertFalse(template.contains("r.requestType() == 'DOI_HANG' ?"));
    }

    @Test
    void stockDispositionLabelsRemainAvailable() {
        assertEquals("Kho hàng lỗi",
            request("TRA_HANG", "DA_NHAN_HANG", "HANG_LOI").stockDispositionLabel());
        assertEquals("Kho bán được",
            request("TRA_HANG", "DA_NHAN_HANG", "HANG_TOT").stockDispositionLabel());
        assertEquals("Thiết bị bảo hành của khách",
            request("BAO_HANH", "DA_NHAN_HANG", "KHONG_NHAP_KHO").stockDispositionLabel());
        assertEquals("Chưa phân loại",
            request("TRA_HANG", "DA_NHAN_HANG", null).stockDispositionLabel());
    }
}
