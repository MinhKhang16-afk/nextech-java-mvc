package vn.nextech.model;

import java.time.LocalDate;
import java.util.List;

/** All aggregate values required by the admin dashboard for one selected period. */
public record AdminDashboardStatistics(
        LocalDate rangeStart,
        LocalDate rangeEnd,
        long revenue,
        long orderCount,
        long waitingOrders,
        long confirmedOrders,
        long shippingOrders,
        long completedOrders,
        long cancelledOrders,
        long customerCount,
        long customerAccountCount,
        long newCustomers,
        List<BirthdayCustomer> birthdays,
        long productCount,
        long sellingProductCount,
        long lowStockCount,
        long outOfStockCount,
        List<RevenuePoint> revenueChart,
        List<BestSellingProduct> topProducts,
        List<TopCustomer> topCustomers) {
}
