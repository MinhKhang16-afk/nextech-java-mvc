package vn.nextech.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.ProductForm;
import vn.nextech.model.AdminDashboardStatistics;
import vn.nextech.model.RevenueAiSnapshot;
import vn.nextech.service.AIAnalyticsService;
import vn.nextech.service.StatisticsService;
import vn.nextech.repository.OrderRepository;
import vn.nextech.repository.AdminAnalyticsRepository;
import vn.nextech.service.InventoryManagementService;
import vn.nextech.model.DashboardStatusPoint;
import vn.nextech.repository.ShopRepository;
import vn.nextech.service.ImageService;
import vn.nextech.service.MarkdownReportRenderer;
import vn.nextech.service.OrderService;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/quan-tri")
public class AdminController {
    private static final Set<String> PERIODS = Set.of("DAY", "WEEK", "MONTH", "YEAR");

    private final OrderRepository orders;
    private final OrderService orderService;
    private final ShopRepository products;
    private final ImageService images;
    private final StatisticsService statistics;
    private final AIAnalyticsService aiReports;
    private final MarkdownReportRenderer markdownReportRenderer;
    private final AdminAnalyticsRepository analytics;
    private final InventoryManagementService inventory;

    public AdminController(OrderRepository orders, OrderService orderService,
                           ShopRepository products, ImageService images,
                           StatisticsService statistics,
                           AIAnalyticsService aiReports,
                           MarkdownReportRenderer markdownReportRenderer,
                           AdminAnalyticsRepository analytics,
                           InventoryManagementService inventory) {
        this.orders = orders;
        this.orderService = orderService;
        this.products = products;
        this.images = images;
        this.statistics = statistics;
        this.aiReports = aiReports;
        this.markdownReportRenderer = markdownReportRenderer;
        this.analytics = analytics;
        this.inventory = inventory;
    }

    @GetMapping({"", "/"})
    public String dashboard(
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer categoryId,
            Model m) {

        if (!PERIODS.contains(period)) period = "MONTH";
        if (date == null) date = LocalDate.now();
        if (categoryId != null) {
            int requestedCategoryId = categoryId;
            boolean categoryExists = products.categories().stream()
                .anyMatch(c -> c.id() == requestedCategoryId);
            if (!categoryExists) categoryId = null;
        }

        AdminDashboardStatistics stats = statistics.dashboard(period, date, categoryId);

        m.addAttribute("period", period);
        m.addAttribute("filterDate", date);
        m.addAttribute("categoryId", categoryId);
        m.addAttribute("categories", products.categories());
        m.addAttribute("rangeStart", stats.rangeStart());
        m.addAttribute("rangeEnd", stats.rangeEnd());

        m.addAttribute("revenue", stats.revenue());
        m.addAttribute("orderCount", stats.orderCount());
        m.addAttribute("waitingOrders", stats.waitingOrders());
        m.addAttribute("confirmedOrders", stats.confirmedOrders());
        m.addAttribute("shippingOrders", stats.shippingOrders());
        m.addAttribute("completedOrders", stats.completedOrders());
        m.addAttribute("cancelledOrders", stats.cancelledOrders());

        m.addAttribute("customerCount", stats.customerCount());
        m.addAttribute("customerAccountCount", stats.customerAccountCount());
        m.addAttribute("newCustomers", stats.newCustomers());
        m.addAttribute("productCount", stats.productCount());
        m.addAttribute("sellingProductCount", stats.sellingProductCount());
        m.addAttribute("lowStockCount", stats.lowStockCount());
        m.addAttribute("outOfStockCount", stats.outOfStockCount());

        m.addAttribute("revenueChart", stats.revenueChart());
        long maxStatus = Math.max(1L, Math.max(stats.waitingOrders(),
            Math.max(stats.confirmedOrders(), Math.max(stats.shippingOrders(),
            Math.max(stats.completedOrders(), stats.cancelledOrders())))));
        m.addAttribute("orderStatusChart", List.of(
            new DashboardStatusPoint("Chờ xác nhận", stats.waitingOrders(), chartPercent(stats.waitingOrders(), maxStatus), "pending"),
            new DashboardStatusPoint("Đã xác nhận", stats.confirmedOrders(), chartPercent(stats.confirmedOrders(), maxStatus), "confirmed"),
            new DashboardStatusPoint("Đang giao", stats.shippingOrders(), chartPercent(stats.shippingOrders(), maxStatus), "shipping"),
            new DashboardStatusPoint("Hoàn thành", stats.completedOrders(), chartPercent(stats.completedOrders(), maxStatus), "completed"),
            new DashboardStatusPoint("Đã hủy", stats.cancelledOrders(), chartPercent(stats.cancelledOrders(), maxStatus), "cancelled")
        ));
        m.addAttribute("aiEnabled", aiReports.isEnabled());

        return "admin/dashboard";
    }



    @PostMapping("/ai/bao-cao")
    public String generateAiReport(
            @RequestParam(defaultValue = "MONTH") String period,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Integer categoryId,
            Model model,
            RedirectAttributes flash) {

        if (!aiReports.isEnabled()) {
            flash.addFlashAttribute("error",
                "AI chưa được cấu hình. Hãy thêm GEMINI_API_KEY vào file .env rồi khởi động lại web.");
            return "redirect:/quan-tri";
        }

        if (!PERIODS.contains(period)) period = "MONTH";
        if (date == null) date = LocalDate.now();
        if (categoryId != null) {
            int requestedCategory = categoryId;
            boolean exists = products.categories().stream().anyMatch(c -> c.id() == requestedCategory);
            if (!exists) categoryId = null;
        }

        String categoryLabel = "Tất cả danh mục";
        if (categoryId != null) {
            for (var category : products.categories()) {
                if (category.id() == categoryId) {
                    categoryLabel = category.name();
                    break;
                }
            }
        }

        RevenueAiSnapshot snapshot =
            statistics.revenueAiSnapshot(period, date, categoryId, categoryLabel);
        String periodLabel = snapshot.periodLabel();

        try {
            String reportMarkdown = aiReports.generateRevenueReport(snapshot);
            model.addAttribute("reportHtml", markdownReportRenderer.render(reportMarkdown));
            model.addAttribute("periodLabel", periodLabel);
            model.addAttribute("categoryLabel", categoryLabel);
            model.addAttribute("modelName", aiReports.model());
            model.addAttribute("generatedAt", ZonedDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh")));
            return "admin/ai-report";
        } catch (IllegalStateException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
            return "redirect:/quan-tri";
        }
    }

    @GetMapping("/don-hang")
    public String orderList(
            @RequestParam(name = "q", defaultValue = "") String query,
            @RequestParam(defaultValue = "all") String status,
            @RequestParam(defaultValue = "all") String paymentMethod,
            @RequestParam(defaultValue = "all") String paymentStatus,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int requestedPage,
            Model m) {

        String q = query.trim();
        if (q.length() > 100) q = q.substring(0, 100);
        if (!List.of("all", "CHO_XAC_NHAN", "DA_XAC_NHAN", "DANG_GIAO", "HOAN_TAT", "DA_HUY").contains(status))
            status = "all";
        if (!List.of("all", "COD", "CHUYEN_KHOAN").contains(paymentMethod))
            paymentMethod = "all";
        if (!List.of("all", "CHUA_THANH_TOAN", "CHO_KIEM_TRA", "DA_THANH_TOAN").contains(paymentStatus))
            paymentStatus = "all";

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            LocalDate swap = fromDate;
            fromDate = toDate;
            toDate = swap;
            m.addAttribute("filterNotice", "Khoảng ngày đã được tự động sắp xếp lại.");
        }

        LocalDateTime from = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime to = toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        long total = orders.countAdmin(q, "all".equals(status) ? null : status,
            "all".equals(paymentMethod) ? null : paymentMethod,
            "all".equals(paymentStatus) ? null : paymentStatus, from, to);
        int pageSize = 20;
        int totalPages = Math.max(1, (int) Math.ceil(total / (double) pageSize));
        int page = Math.min(Math.max(0, requestedPage), totalPages - 1);

        m.addAttribute("q", q);
        m.addAttribute("status", status);
        m.addAttribute("paymentMethod", paymentMethod);
        m.addAttribute("paymentStatus", paymentStatus);
        m.addAttribute("fromDate", fromDate);
        m.addAttribute("toDate", toDate);
        m.addAttribute("orders", orders.searchAdmin(q,
            "all".equals(status) ? null : status,
            "all".equals(paymentMethod) ? null : paymentMethod,
            "all".equals(paymentStatus) ? null : paymentStatus,
            from, to, pageSize, page * pageSize));
        m.addAttribute("allOrderCount", orders.countOrders());
        m.addAttribute("resultCount", total);
        m.addAttribute("currentPage", page);
        m.addAttribute("totalPages", totalPages);
        m.addAttribute("startNumber", total == 0 ? 0 : page * pageSize + 1);
        m.addAttribute("endNumber", Math.min((page + 1) * pageSize, total));
        return "admin/orders";
    }

    @GetMapping("/don-hang/{id}")
    public String detail(@PathVariable long id, Model m) {
        m.addAttribute("order", orders.get(id));
        m.addAttribute("lines", orders.lines(id));
        return "admin/order";
    }

    @PostMapping("/don-hang/{id}/trang-thai")
    public String status(@PathVariable long id, @RequestParam String status,
                         RedirectAttributes flash) {
        try {
            orderService.changeStatus(id, status);
            flash.addFlashAttribute("message", "Đã cập nhật trạng thái đơn hàng");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/don-hang/" + id;
    }

    @PostMapping("/don-hang/{id}/xac-nhan-thanh-toan")
    public String confirmTransferPayment(
            @PathVariable long id,
            @RequestParam(name = "transactionCode", required = false) String transactionCode,
            RedirectAttributes flash) {
        try {
            orderService.confirmTransferPayment(id, transactionCode);
            flash.addFlashAttribute("message", "Đã xác nhận thanh toán chuyển khoản thành công");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/don-hang/" + id;
    }

    @GetMapping("/san-pham")
    public String products(Model m) {
        m.addAttribute("products", products.allAdmin());
        LocalDateTime allTimeFrom = LocalDateTime.of(2000, 1, 1, 0, 0);
        LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        m.addAttribute("topProducts", analytics.bestSellingProducts(allTimeFrom, now.plusSeconds(1), null));
        List<vn.nextech.model.InventoryProduct> inventoryRows = inventory.overview();
        m.addAttribute("inventoryProducts", inventoryRows);
        m.addAttribute("lowStockProducts", inventoryRows.stream()
            .filter(vn.nextech.model.InventoryProduct::lowStock).toList());
        m.addAttribute("stagnantProducts", inventoryRows.stream()
            .filter(vn.nextech.model.InventoryProduct::stagnant).toList());
        return "admin/products";
    }

    @PostMapping("/san-pham/{id}/nhap-kho")
    public String restockProduct(@PathVariable int id,
                                 @RequestParam int quantity,
                                 RedirectAttributes flash) {
        try {
            inventory.restock(id, quantity);
            flash.addFlashAttribute("message", "Đã nhập thêm " + quantity + " sản phẩm vào kho.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    @PostMapping("/san-pham/{id}/sale/ap-dung")
    public String applyManualProductSale(@PathVariable int id,
                                         @RequestParam int discountPercent,
                                         @RequestParam(defaultValue = "7") int durationDays,
                                         RedirectAttributes flash) {
        try {
            inventory.applyDiscount(id, discountPercent, durationDays);
            flash.addFlashAttribute("message",
                "Đã áp dụng sale thủ công " + discountPercent + "% trong " + durationDays
                    + " ngày. Không cần gọi AI; giá gốc được giữ nguyên.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    @PostMapping("/san-pham/sale-dong-loat")
    public String applyManualBulkSale(
            @RequestParam(name = "selectedProductIds", required = false) List<Integer> selectedProductIds,
            @RequestParam Map<String, String> formFields,
            @RequestParam(defaultValue = "7") int durationDays,
            RedirectAttributes flash) {
        try {
            if (selectedProductIds == null || selectedProductIds.isEmpty()) {
                throw new IllegalArgumentException("Hãy chọn ít nhất một sản phẩm để sale.");
            }
            Map<Integer, Integer> discounts = new LinkedHashMap<>();
            for (Integer productId : selectedProductIds) {
                if (productId == null || productId <= 0) {
                    throw new IllegalArgumentException("Mã sản phẩm được chọn không hợp lệ.");
                }
                final int discountPercent;
                try {
                    discountPercent = Integer.parseInt(formFields.getOrDefault(
                        "discountPercent_" + productId, ""));
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Hãy chọn phần trăm sale cho từng sản phẩm.");
                }
                if (discountPercent < 5 || discountPercent > 60) {
                    throw new IllegalArgumentException("Mức sale phải nằm trong khoảng 5–60%.");
                }
                if (discounts.putIfAbsent(productId, discountPercent) != null) {
                    throw new IllegalArgumentException("Danh sách có sản phẩm bị chọn trùng.");
                }
            }
            int applied = inventory.applyDiscounts(discounts, durationDays);
            flash.addFlashAttribute("message",
                "Đã áp dụng sale thủ công cho " + applied + " sản phẩm trong " + durationDays
                    + " ngày. Bạn có thể tùy chỉnh phần trăm riêng cho từng sản phẩm.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    @PostMapping("/san-pham/{id}/sale/xoa")
    public String clearProductSale(@PathVariable int id, RedirectAttributes flash) {
        try {
            inventory.clearDiscount(id);
            flash.addFlashAttribute("message", "Đã kết thúc chương trình sale của sản phẩm.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    @GetMapping("/san-pham/them")
    public String create(Model m) {
        m.addAttribute("productForm", new ProductForm());
        m.addAttribute("editId", null);
        return "admin/product-form";
    }

    @GetMapping("/san-pham/{id}/sua")
    public String edit(@PathVariable int id, Model m) {
        var p = products.findById(id).orElseThrow(
            () -> new IllegalArgumentException("Không tìm thấy sản phẩm")
        );
        m.addAttribute("productForm", ProductForm.from(p));
        m.addAttribute("editId", id);
        m.addAttribute("currentImage", p.image());
        return "admin/product-form";
    }

    @PostMapping("/san-pham/luu")
    public String save(@RequestParam(required = false) Integer id,
                       ProductForm productForm,
                       @RequestParam(name = "file", required = false) MultipartFile file,
                       Model model, RedirectAttributes flash) {
        String warning = validate(productForm);
        if (warning != null) return invalid(model, id, productForm, warning);
        try {
            String oldImage = id == null
                ? "assets/img/products/default.svg"
                : products.findById(id).orElseThrow(
                    () -> new IllegalArgumentException("Không tìm thấy sản phẩm")
                ).image();
            String uploaded = images.save(file);
            String image = uploaded == null ? oldImage : uploaded;
            if (id == null) products.create(productForm, image);
            else products.update(id, productForm, image);
            flash.addFlashAttribute("message", "Đã lưu sản phẩm");
            return "redirect:/quan-tri/san-pham";
        } catch (IOException | IllegalArgumentException | DataIntegrityViolationException ex) {
            return invalid(model, id, productForm, "Không thể lưu: " + ex.getMessage());
        }
    }

    private String invalid(Model m, Integer id, ProductForm f, String message) {
        m.addAttribute("productForm", f);
        m.addAttribute("editId", id);
        m.addAttribute("error", message);
        if (id != null) {
            products.findById(id).ifPresent(p -> m.addAttribute("currentImage", p.image()));
        }
        return "admin/product-form";
    }

    private int chartPercent(long value, long max) {
        return value <= 0 ? 0 : Math.max(4, (int) Math.round(value * 100.0 / max));
    }

    private String validate(ProductForm f) {
        if (f.getSku() == null || !f.getSku().matches("[A-Za-z0-9_-]{2,30}"))
            return "Mã sản phẩm 2–30 ký tự chữ/số";
        if (f.getName() == null || f.getName().isBlank() || f.getName().length() > 150)
            return "Tên sản phẩm không hợp lệ";
        if (f.getCategoryId() < 1 ||
                products.categories().stream().noneMatch(c -> c.id() == f.getCategoryId()))
            return "Danh mục không hợp lệ";
        if (f.getPrice() < 0 || f.getPrice() > 999_999_999_999L)
            return "Giá sản phẩm không hợp lệ";
        if (f.getStock() < 0 || f.getStock() > 1_000_000)
            return "Số lượng tồn không hợp lệ";
        if (f.getDescription() != null && f.getDescription().length() > 10000)
            return "Mô tả quá dài";
        return null;
    }
}
