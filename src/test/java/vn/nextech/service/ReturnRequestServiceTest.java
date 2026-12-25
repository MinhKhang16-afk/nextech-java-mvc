package vn.nextech.service;

import org.junit.jupiter.api.Test;
import vn.nextech.model.ShopOrder;
import vn.nextech.model.ReturnRequest;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.ReturnRequestRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.*;

class ReturnRequestServiceTest {
    private final ReturnRequestRepository requests = mock(ReturnRequestRepository.class);
    private final OrderRepository orders = mock(OrderRepository.class);
    private final ReturnRequestService service = new ReturnRequestService(requests, orders, 5);

    private ShopOrder completedOrder(LocalDateTime orderedAt) {
        return new ShopOrder(
            10L, "DH-10", "Nguyen Van A", "0900000000", "HCMC", "",
            100000L, "HOAN_TAT", orderedAt,
            "COD", "DA_THANH_TOAN", null, null
        );
    }

    private void prepareOrder(LocalDateTime completedAt) {
        when(orders.lockOwnedByAccount(10L, 20L))
            .thenReturn(Optional.of(completedOrder(completedAt.minusDays(1))));
        when(orders.completedAt(10L)).thenReturn(Optional.of(completedAt));
        when(requests.purchasedQuantity(10L, 5)).thenReturn(1);
        when(requests.activeRequestedQuantity(10L, 5)).thenReturn(0);
    }

    @Test
    void acceptsReturnWithinFiveDaysFromCompletion() {
        LocalDateTime completedAt = LocalDateTime.now().minusDays(4);
        prepareOrder(completedAt);

        service.request(10L, 20L, 5, 1, "DOI_TRA", "Sản phẩm bị lỗi màn hình.");

        verify(requests).create(10L, 20L, 5, 1, "DOI_TRA", "Sản phẩm bị lỗi màn hình.");
    }

    @Test
    void rejectsReturnAfterFiveDays() {
        LocalDateTime completedAt = LocalDateTime.now().minusDays(6);
        prepareOrder(completedAt);

        IllegalArgumentException error = assertThrows(
            IllegalArgumentException.class,
            () -> service.request(10L, 20L, 5, 1, "DOI_TRA", "Sản phẩm bị lỗi màn hình.")
        );

        assertTrue(error.getMessage().contains("hết thời hạn đổi/trả"));
        verify(requests, never()).create(anyLong(), anyLong(), anyInt(), anyInt(), anyString(), anyString());
    }

    @Test
    void acceptsWarrantyRequestAfterReturnWindow() {
        LocalDateTime completedAt = LocalDateTime.now().minusDays(20);
        prepareOrder(completedAt);

        service.request(10L, 20L, 5, 1, "BAO_HANH", "Thiết bị không khởi động được.");

        verify(requests).create(10L, 20L, 5, 1, "BAO_HANH", "Thiết bị không khởi động được.");
    }

    @Test
    void returnsOnlyUnrequestedQuantityForCustomerForm() {
        when(requests.purchasedQuantity(10L, 5)).thenReturn(3);
        when(requests.activeRequestedQuantity(10L, 5)).thenReturn(2);

        assertEquals(1, service.remainingRequestQuantity(10L, 5));
    }

    @Test
    void neverReturnsNegativeRemainingQuantity() {
        when(requests.purchasedQuantity(10L, 5)).thenReturn(1);
        when(requests.activeRequestedQuantity(10L, 5)).thenReturn(3);

        assertEquals(0, service.remainingRequestQuantity(10L, 5));
    }

    @Test
    void completesWarrantyRequestWithAdminNote() {
        ReturnRequest request = new ReturnRequest(
            7L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị không khởi động được.",
            "DA_NHAN_HANG", null, false, LocalDateTime.now(), LocalDateTime.now()
        );
        when(requests.lockById(7L)).thenReturn(Optional.of(request));

        service.markWarrantyCompleted(7L, "Đã thay cáp sạc và kiểm tra hoạt động.");

        verify(requests).updateStatus(
            7L, "DA_BAO_HANH", "Đã thay cáp sạc và kiểm tra hoạt động.", false
        );
    }

    @Test
    void refusesToCompleteReturnRequestAsWarranty() {
        ReturnRequest request = new ReturnRequest(
            8L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Sản phẩm bị lỗi màn hình.",
            "DA_NHAN_HANG", null, false, LocalDateTime.now(), LocalDateTime.now()
        );
        when(requests.lockById(8L)).thenReturn(Optional.of(request));

        assertThrows(IllegalArgumentException.class,
            () -> service.markWarrantyCompleted(8L, "Đã xử lý."));
        verify(requests, never()).updateStatus(anyLong(), anyString(), any(), anyBoolean());
    }

    @Test
    void policyMarksReturnWindowExpiredAfterFiveDays() {
        LocalDateTime completedAt = LocalDateTime.now().minusDays(6);
        when(orders.completedAt(10L)).thenReturn(Optional.of(completedAt));

        var policy = service.policyForOrder(10L, completedAt.minusDays(1));

        assertEquals(5, policy.returnWindowDays());
        assertEquals(completedAt.plusDays(5), policy.returnDeadline());
        assertFalse(policy.returnEligible());
    }

    @Test
    void policyKeepsReturnAvailableWithinFiveDays() {
        LocalDateTime completedAt = LocalDateTime.now().minusDays(2);
        when(orders.completedAt(10L)).thenReturn(Optional.of(completedAt));

        var policy = service.policyForOrder(10L, completedAt.minusDays(1));

        assertTrue(policy.returnEligible());
    }
}
