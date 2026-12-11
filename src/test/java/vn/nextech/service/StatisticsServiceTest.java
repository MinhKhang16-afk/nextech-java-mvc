package vn.nextech.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vn.nextech.model.BestSellingProduct;
import vn.nextech.model.RevenueAiSnapshot;
import vn.nextech.repository.AdminAnalyticsRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StatisticsServiceTest {

    @Mock
    private AdminAnalyticsRepository analytics;

    @InjectMocks
    private StatisticsService statistics;

    @Test
    void buildsMonthlySnapshotUsingCurrentAndPreviousMonth() {
        when(analytics.bestSellingProducts(any(LocalDateTime.class), any(LocalDateTime.class), isNull()))
            .thenReturn(
                List.of(new BestSellingProduct("Laptop Nex", "Laptop", 5, 45_000_000L)),
                List.of(new BestSellingProduct("Phone Nex", "Điện thoại", 3, 24_000_000L))
            );
        when(analytics.revenue(any(LocalDateTime.class), any(LocalDateTime.class), isNull()))
            .thenReturn(150_000_000L, 100_000_000L);
        when(analytics.totalOrders(any(LocalDateTime.class), any(LocalDateTime.class), isNull()))
            .thenReturn(12L, 9L);
        when(analytics.ordersByStatus(any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq("HOAN_TAT")))
            .thenReturn(8L, 6L);
        when(analytics.ordersByStatus(any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq("CHO_XAC_NHAN"))).thenReturn(2L);
        when(analytics.ordersByStatus(any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq("DANG_GIAO"))).thenReturn(1L);
        when(analytics.ordersByStatus(any(LocalDateTime.class), any(LocalDateTime.class),
                isNull(), eq("DA_HUY"))).thenReturn(1L);
        when(analytics.activeProducts(isNull())).thenReturn(40L);
        when(analytics.lowStockProducts(isNull())).thenReturn(4L);
        when(analytics.outOfStockProducts(isNull())).thenReturn(2L);

        RevenueAiSnapshot result = statistics.revenueAiSnapshot(
            "MONTH", LocalDate.of(2026, 6, 15), null, "Tất cả danh mục"
        );

        assertEquals("Tháng 06/2026", result.periodLabel());
        assertEquals(150_000_000L, result.currentRevenue());
        assertEquals(100_000_000L, result.previousRevenue());
        assertEquals(12L, result.currentOrders());
        assertEquals(9L, result.previousOrders());
        assertEquals(8L, result.currentCompletedOrders());
        assertEquals(6L, result.previousCompletedOrders());
        assertEquals("Laptop Nex", result.currentTopProducts().get(0).get("name"));
        assertEquals("Phone Nex", result.previousTopProducts().get(0).get("name"));
    }
}
