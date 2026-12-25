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
    private final InventoryManagementService inventory = mock(InventoryManagementService.class);
    private final ReturnRequestService service = new ReturnRequestService(requests, orders, inventory, 5);

    private ShopOrder completedOrder(LocalDateTime orderedAt) {
        return new ShopOrder(
            10L, "DH-10", "Nguyen Van A", "0900000000", "HCMC", "",
            100000L, "HOAN_TAT", orderedAt,
            "COD", "DA_THANH_TOAN", null, null
        );
    }

    private void prepareOrder(LocalDateTime purchaseAt) {
        when(orders.lockOwnedByAccount(10L, 20L))
            .thenReturn(Optional.of(completedOrder(purchaseAt)));
        when(requests.purchasedQuantity(10L, 5)).thenReturn(1);
        when(requests.activeRequestedQuantity(10L, 5)).thenReturn(0);
    }

    @Test
    void acceptsExchangeWithinFiveDaysFromPurchase() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(4);
        prepareOrder(purchaseAt);

        service.request(10L, 20L, 5, 1, "DOI_HANG", "Sản phẩm bị lỗi màn hình.");

        verify(requests).create(10L, 20L, 5, 1, "DOI_HANG", "Sản phẩm bị lỗi màn hình.");
    }

    @Test
    void acceptsReturnWithinFiveDaysFromPurchase() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(4);
        prepareOrder(purchaseAt);

        service.request(10L, 20L, 5, 1, "TRA_HANG", "Sản phẩm không dùng được.");

        verify(requests).create(10L, 20L, 5, 1, "TRA_HANG", "Sản phẩm không dùng được.");
    }

    @Test
    void rejectsExchangeAndReturnAfterFiveDays() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(6);
        prepareOrder(purchaseAt);

        assertThrows(IllegalArgumentException.class,
            () -> service.request(10L, 20L, 5, 1, "DOI_HANG", "Sản phẩm bị lỗi màn hình."));
        assertThrows(IllegalArgumentException.class,
            () -> service.request(10L, 20L, 5, 1, "TRA_HANG", "Sản phẩm bị lỗi màn hình."));
        verify(requests, never()).create(anyLong(), anyLong(), anyInt(), anyInt(), anyString(), anyString());
    }

    @Test
    void acceptsWarrantyRequestWithinOneMonthFromPurchase() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(29);
        prepareOrder(purchaseAt);

        service.request(10L, 20L, 5, 1, "BAO_HANH", "Thiết bị không khởi động được.");

        verify(requests).create(10L, 20L, 5, 1, "BAO_HANH", "Thiết bị không khởi động được.");
    }

    @Test
    void rejectsWarrantyRequestAfterOneMonth() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusMonths(1).minusDays(1);
        prepareOrder(purchaseAt);

        assertThrows(IllegalArgumentException.class,
            () -> service.request(10L, 20L, 5, 1, "BAO_HANH", "Thiết bị không khởi động được."));
        verify(requests, never()).create(anyLong(), anyLong(), anyInt(), anyInt(), anyString(), anyString());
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
    void classifiesDefectiveReturnedProductIntoFaultyStock() {
        ReturnRequest request = new ReturnRequest(
            12L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Sản phẩm bị lỗi, không dùng được.",
            "DA_DUYET", null, false, LocalDateTime.now(), LocalDateTime.now(),
            null, 0L, null
        );
        when(requests.lockById(12L)).thenReturn(Optional.of(request));

        service.confirmReceived(12L, "HANG_LOI", "Màn hình không lên nguồn.");

        verify(inventory).receiveDefectiveReturn(5, 1, 12L, "Màn hình không lên nguồn.");
        verify(inventory, never()).restock(5, 1);
        verify(requests).updateReceived(12L, "Màn hình không lên nguồn.", "HANG_LOI", false);
    }

    @Test
    void classifiesGoodReturnedProductIntoSaleableStock() {
        ReturnRequest request = new ReturnRequest(
            13L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Khách đổi ý, sản phẩm còn nguyên vẹn.",
            "DA_DUYET", null, false, LocalDateTime.now(), LocalDateTime.now(),
            null, 0L, null
        );
        when(requests.lockById(13L)).thenReturn(Optional.of(request));

        service.confirmReceived(13L, "HANG_TOT", "Đã kiểm tra còn hoạt động tốt.");

        verify(inventory).restock(5, 1);
        verify(inventory, never()).receiveDefectiveReturn(anyInt(), anyInt(), anyLong(), anyString());
        verify(requests).updateReceived(13L, "Đã kiểm tra còn hoạt động tốt.", "HANG_TOT", true);
    }

    @Test
    void exchangeConsumesReplacementFromSaleableStockButDoesNotRefundRevenue() {
        ReturnRequest request = new ReturnRequest(
            14L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Máy lỗi nguồn.",
            "DA_NHAN_HANG", null, false, LocalDateTime.now(), LocalDateTime.now(),
            "HANG_LOI", 0L, null
        );
        when(requests.lockById(14L)).thenReturn(Optional.of(request));

        service.markExchanged(14L, "Đã xuất máy thay thế cùng SKU.");

        verify(inventory).issueExchangeReplacement(5, 1);
        verify(requests).updateStatus(14L, "DA_DOI_HANG", "Đã xuất máy thay thế cùng SKU.", false);
        verify(requests, never()).updateRefunded(anyLong(), anyString(), anyLong());
    }

    @Test
    void refundStoresNetAmountForRevenueAdjustment() {
        ReturnRequest request = new ReturnRequest(
            15L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Sản phẩm lỗi.",
            "DA_NHAN_HANG", null, false, LocalDateTime.now(), LocalDateTime.now(),
            "HANG_LOI", 0L, null
        );
        when(requests.lockById(15L)).thenReturn(Optional.of(request));
        when(requests.calculateRefundAmount(15L)).thenReturn(349000L);

        long amount = service.markRefunded(15L, "Đã hoàn tiền qua chuyển khoản.");

        assertEquals(349000L, amount);
        verify(requests).updateRefunded(15L, "Đã hoàn tiền qua chuyển khoản.", 349000L);
    }

    @Test
    void warrantyRequestedAfterFiveDaysMustBeSentToWorkshopRepairedAndReturnedToCustomer() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(8);
        LocalDateTime requestAt = purchaseAt.plusDays(6);
        when(orders.get(10L)).thenReturn(completedOrder(purchaseAt));
        ReturnRequest received = new ReturnRequest(
            7L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị không khởi động được.",
            "DA_NHAN_HANG", null, false, requestAt, requestAt,
            "KHONG_NHAP_KHO", 0L, null
        );
        ReturnRequest repairing = new ReturnRequest(
            7L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị không khởi động được.",
            "DANG_SUA_CHUA", null, false, requestAt, requestAt,
            "KHONG_NHAP_KHO", 0L, null
        );
        ReturnRequest repaired = new ReturnRequest(
            7L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị không khởi động được.",
            "DA_SUA_XONG", null, false, requestAt, requestAt,
            "KHONG_NHAP_KHO", 0L, null
        );
        when(requests.lockById(7L)).thenReturn(Optional.of(received), Optional.of(repairing), Optional.of(repaired));

        service.sendWarrantyToWorkshop(7L, "Phiếu xưởng PX-001");
        service.markWarrantyRepaired(7L, "Đã thay cáp nguồn, test đạt.");
        service.returnWarrantyToCustomer(7L, "Khách đã nhận lại thiết bị.");

        verify(requests).updateStatus(7L, "DANG_SUA_CHUA", "Phiếu xưởng PX-001", false);
        verify(requests).updateStatus(7L, "DA_SUA_XONG", "Đã thay cáp nguồn, test đạt.", false);
        verify(requests).updateStatus(7L, "DA_TRA_KHACH", "Khách đã nhận lại thiết bị.", false);
        verify(inventory, never()).restock(anyInt(), anyInt());
        verify(inventory, never()).receiveDefectiveReturn(anyInt(), anyInt(), anyLong(), anyString());
    }

    @Test
    void warrantyRequestInFirstFiveDaysMustBeExchangedOneToOne() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(4);
        LocalDateTime requestAt = purchaseAt.plusDays(4);
        when(orders.get(10L)).thenReturn(completedOrder(purchaseAt));
        ReturnRequest received = new ReturnRequest(
            9L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị lỗi nguồn.",
            "DA_NHAN_HANG", null, false, requestAt, requestAt,
            "KHONG_NHAP_KHO", 0L, null
        );
        when(requests.lockById(9L)).thenReturn(Optional.of(received));

        assertTrue(service.warrantyOneToOneEligible(received));
        service.markExchanged(9L, "Đã xuất máy mới cùng SKU.");

        verify(inventory).issueExchangeReplacement(5, 1);
        verify(requests).updateStatus(9L, "DA_DOI_HANG",
            "Đã xuất máy mới cùng SKU.", false);
        verify(requests, never()).updateRefunded(anyLong(), anyString(), anyLong());
    }

    @Test
    void warrantyRequestInFirstFiveDaysCannotBeSentToWorkshop() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(4);
        LocalDateTime requestAt = purchaseAt.plusDays(4);
        when(orders.get(10L)).thenReturn(completedOrder(purchaseAt));
        ReturnRequest received = new ReturnRequest(
            11L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "BAO_HANH", "Thiết bị lỗi nguồn.",
            "DA_NHAN_HANG", null, false, requestAt, requestAt,
            "KHONG_NHAP_KHO", 0L, null
        );
        when(requests.lockById(11L)).thenReturn(Optional.of(received));

        assertThrows(IllegalArgumentException.class,
            () -> service.sendWarrantyToWorkshop(11L, "Phiếu xưởng PX-002"));
        verify(requests, never()).updateStatus(anyLong(), anyString(), any(), anyBoolean());
    }

    @Test
    void refusesToCompleteReturnRequestAsWarranty() {
        ReturnRequest request = new ReturnRequest(
            8L, 10L, "DH-10", 20L, 5, "Nova X6", 1,
            "DOI_TRA", "Sản phẩm bị lỗi màn hình.",
            "DA_NHAN_HANG", null, false, LocalDateTime.now(), LocalDateTime.now(),
            "HANG_LOI", 0L, null
        );
        when(requests.lockById(8L)).thenReturn(Optional.of(request));

        assertThrows(IllegalArgumentException.class,
            () -> service.sendWarrantyToWorkshop(8L, "Phiếu xưởng PX-002"));
        verify(requests, never()).updateStatus(anyLong(), anyString(), any(), anyBoolean());
    }

    @Test
    void policyUsesPurchaseDateForFiveDayExchangeAndOneMonthWarranty() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusDays(6);
        var policy = service.policyForOrder(purchaseAt);

        assertEquals(purchaseAt, policy.purchaseAt());
        assertEquals(purchaseAt.plusDays(5), policy.exchangeDeadline());
        assertEquals(purchaseAt.plusDays(5), policy.returnDeadline());
        assertEquals(purchaseAt.plusMonths(1), policy.warrantyDeadline());
        assertFalse(policy.exchangeEligible());
        assertFalse(policy.returnEligible());
        assertTrue(policy.warrantyEligible());
    }

    @Test
    void policyDisablesAfterSalesAfterOneMonth() {
        LocalDateTime purchaseAt = LocalDateTime.now().minusMonths(1).minusDays(1);
        var policy = service.policyForOrder(purchaseAt);
        assertFalse(policy.anyEligible());
    }
}
