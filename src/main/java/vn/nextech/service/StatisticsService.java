package vn.nextech.service;

import org.springframework.stereotype.Service;
import vn.nextech.model.AdminDashboardStatistics;
import vn.nextech.model.BestSellingProduct;
import vn.nextech.model.RevenueAiSnapshot;
import vn.nextech.repository.AdminAnalyticsRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StatisticsService {
    private static final DateTimeFormatter DATE_FORMAT =
        DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH_FORMAT =
        DateTimeFormatter.ofPattern("MM/yyyy");

    private final AdminAnalyticsRepository analytics;

    public StatisticsService(AdminAnalyticsRepository analytics) {
        this.analytics = analytics;
    }

    public AdminDashboardStatistics dashboard(String period, LocalDate referenceDate,
                                               Integer categoryId) {
        PeriodWindow current = periodWindow(period, referenceDate);
        LocalDateTime from = current.start().atStartOfDay();
        LocalDateTime to = current.end().atStartOfDay();

        return new AdminDashboardStatistics(
            current.start(),
            current.end().minusDays(1),
            analytics.revenue(from, to, categoryId),
            analytics.totalOrders(from, to, categoryId),
            analytics.ordersByStatus(from, to, categoryId, "CHO_XAC_NHAN"),
            analytics.ordersByStatus(from, to, categoryId, "DA_XAC_NHAN"),
            analytics.ordersByStatus(from, to, categoryId, "DANG_GIAO"),
            analytics.ordersByStatus(from, to, categoryId, "HOAN_TAT"),
            analytics.ordersByStatus(from, to, categoryId, "DA_HUY"),
            analytics.totalCustomers(),
            analytics.customerAccounts(),
            analytics.newCustomers(
                referenceDate.withDayOfMonth(1),
                referenceDate.withDayOfMonth(1).plusMonths(1)
            ),
            analytics.birthdaysInMonth(referenceDate.getMonthValue()),
            analytics.activeProducts(categoryId),
            analytics.sellingProducts(categoryId),
            analytics.lowStockProducts(categoryId),
            analytics.outOfStockProducts(categoryId),
            analytics.revenueChart(period, from, to, categoryId),
            analytics.bestSellingProducts(from, to, categoryId),
            analytics.topCustomers(from, to, categoryId)
        );
    }

    public RevenueAiSnapshot revenueAiSnapshot(String period, LocalDate referenceDate,
                                                Integer categoryId, String categoryLabel) {
        PeriodWindow current = periodWindow(period, referenceDate);
        LocalDate previousStart = previousPeriodStart(period, current.start());

        LocalDateTime from = current.start().atStartOfDay();
        LocalDateTime to = current.end().atStartOfDay();
        LocalDateTime previousFrom = previousStart.atStartOfDay();
        LocalDateTime previousTo = current.start().atStartOfDay();

        List<Map<String, Object>> currentProducts =
            toAiProductData(analytics.bestSellingProducts(from, to, categoryId));
        List<Map<String, Object>> previousProducts =
            toAiProductData(analytics.bestSellingProducts(previousFrom, previousTo, categoryId));

        return new RevenueAiSnapshot(
            periodLabel(period, current),
            categoryLabel,
            analytics.revenue(from, to, categoryId),
            analytics.revenue(previousFrom, previousTo, categoryId),
            analytics.totalOrders(from, to, categoryId),
            analytics.totalOrders(previousFrom, previousTo, categoryId),
            analytics.ordersByStatus(from, to, categoryId, "HOAN_TAT"),
            analytics.ordersByStatus(previousFrom, previousTo, categoryId, "HOAN_TAT"),
            analytics.ordersByStatus(from, to, categoryId, "CHO_XAC_NHAN"),
            analytics.ordersByStatus(from, to, categoryId, "DANG_GIAO"),
            analytics.ordersByStatus(from, to, categoryId, "DA_HUY"),
            analytics.activeProducts(categoryId),
            analytics.lowStockProducts(categoryId),
            analytics.outOfStockProducts(categoryId),
            currentProducts,
            previousProducts
        );
    }

    private List<Map<String, Object>> toAiProductData(List<BestSellingProduct> products) {
        return products.stream().map(product -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", product.name());
            item.put("category", product.category());
            item.put("quantity", product.quantity());
            item.put("completedRevenueVnd", product.revenue());
            return item;
        }).toList();
    }

    private PeriodWindow periodWindow(String period, LocalDate referenceDate) {
        LocalDate start = switch (period) {
            case "DAY" -> referenceDate;
            case "WEEK" -> referenceDate.with(DayOfWeek.MONDAY);
            case "YEAR" -> referenceDate.withDayOfYear(1);
            default -> referenceDate.withDayOfMonth(1);
        };
        LocalDate end = switch (period) {
            case "DAY" -> start.plusDays(1);
            case "WEEK" -> start.plusWeeks(1);
            case "YEAR" -> start.plusYears(1);
            default -> start.plusMonths(1);
        };
        return new PeriodWindow(start, end);
    }

    private LocalDate previousPeriodStart(String period, LocalDate currentStart) {
        return switch (period) {
            case "DAY" -> currentStart.minusDays(1);
            case "WEEK" -> currentStart.minusWeeks(1);
            case "YEAR" -> currentStart.minusYears(1);
            default -> currentStart.minusMonths(1);
        };
    }

    private String periodLabel(String period, PeriodWindow current) {
        LocalDate start = current.start();
        return switch (period) {
            case "DAY" -> "Ngày " + start.format(DATE_FORMAT);
            case "WEEK" -> "Tuần " + start.format(DATE_FORMAT)
                + " – " + current.end().minusDays(1).format(DATE_FORMAT);
            case "YEAR" -> "Năm " + start.getYear();
            default -> "Tháng " + start.format(MONTH_FORMAT);
        };
    }

    private record PeriodWindow(LocalDate start, LocalDate end) {
    }
}
