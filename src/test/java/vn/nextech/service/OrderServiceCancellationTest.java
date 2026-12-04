package vn.nextech.service;

import org.junit.jupiter.api.Test;
import vn.nextech.model.ShopOrder;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.ShopRepository;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class OrderServiceCancellationTest {

    private ShopOrder order(String status, String method, String paymentStatus) {
        return new ShopOrder(
            8L, "DH-TEST", "Nguyen Van A", "0900000000", "HCMC",
            "", 100000L, status, LocalDateTime.now(),
            method, paymentStatus, null, null
        );
    }

    @Test
    void cancelsOwnedPendingCodOrderAndRestocksOnce() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderService service = new OrderService(orders, mock(ShopRepository.class));
        when(orders.lockOwnedByAccount(8L, 3L))
            .thenReturn(Optional.of(order("CHO_XAC_NHAN", "COD", "CHUA_THANH_TOAN")));

        service.cancelCustomerOrder(8L, 3L);

        verify(orders).restock(8L);
        verify(orders).updateStatus(8L, "DA_HUY");
        verify(orders).addStatusHistory(
            8L, "DA_HUY",
            "Khách hàng đã chủ động hủy đơn trước khi cửa hàng xác nhận."
        );
    }

    @Test
    void refusesTransferOrderSoRefundIsNotFaked() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderService service = new OrderService(orders, mock(ShopRepository.class));
        when(orders.lockOwnedByAccount(8L, 3L))
            .thenReturn(Optional.of(order("CHO_XAC_NHAN", "CHUYEN_KHOAN", "CHO_KIEM_TRA")));

        assertThrows(IllegalArgumentException.class, () -> service.cancelCustomerOrder(8L, 3L));

        verify(orders, never()).restock(anyLong());
        verify(orders, never()).updateStatus(anyLong(), anyString());
    }

    @Test
    void refusesCancellationAfterStoreHasConfirmed() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderService service = new OrderService(orders, mock(ShopRepository.class));
        when(orders.lockOwnedByAccount(8L, 3L))
            .thenReturn(Optional.of(order("DA_XAC_NHAN", "COD", "CHUA_THANH_TOAN")));

        assertThrows(IllegalArgumentException.class, () -> service.cancelCustomerOrder(8L, 3L));

        verify(orders, never()).restock(anyLong());
    }

    @Test
    void refusesOrderThatDoesNotBelongToCustomer() {
        OrderRepository orders = mock(OrderRepository.class);
        OrderService service = new OrderService(orders, mock(ShopRepository.class));
        when(orders.lockOwnedByAccount(8L, 3L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.cancelCustomerOrder(8L, 3L));

        verify(orders, never()).restock(anyLong());
    }
}
