package vn.nextech.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.AiSaleSuggestion;
import vn.nextech.model.InventoryProduct;
import vn.nextech.service.AIAnalyticsService;
import vn.nextech.service.InventoryManagementService;
import vn.nextech.service.MarkdownReportRenderer;
import vn.nextech.service.StatisticsService;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

@Controller
@RequestMapping("/quan-tri/ai")
public class AdminAiController {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final AIAnalyticsService ai;
    private final InventoryManagementService inventory;
    private final StatisticsService statistics;
    private final MarkdownReportRenderer markdown;
    private final ObjectMapper mapper;

    public AdminAiController(AIAnalyticsService ai,
                             InventoryManagementService inventory,
                             StatisticsService statistics,
                             MarkdownReportRenderer markdown,
                             ObjectMapper mapper) {
        this.ai = ai;
        this.inventory = inventory;
        this.statistics = statistics;
        this.markdown = markdown;
        this.mapper = mapper;
    }

    @GetMapping
    public String home(Model model) {
        model.addAttribute("aiEnabled", ai.isEnabled());
        model.addAttribute("task", "GENERAL");
        model.addAttribute("prompt", "");
        model.addAttribute("saleSuggestions", List.of());
        model.addAttribute("inventoryCount", inventory.overview().size());
        return "admin/ai-workspace";
    }

    @PostMapping("/hoi")
    public String ask(@RequestParam(defaultValue = "GENERAL") String task,
                      @RequestParam(defaultValue = "") String prompt,
                      Model model,
                      HttpSession session) {
        // A new AI task invalidates any previous sale proposal so stale recommendations cannot be applied.
        session.removeAttribute("AI_SALE_SUGGESTIONS");
        String safePrompt = prompt == null ? "" : prompt.trim();
        if (safePrompt.length() > 2500) safePrompt = safePrompt.substring(0, 2500);
        if (safePrompt.isBlank()) safePrompt = defaultPrompt(task);

        model.addAttribute("aiEnabled", ai.isEnabled());
        model.addAttribute("task", task);
        model.addAttribute("prompt", safePrompt);
        model.addAttribute("saleSuggestions", List.of());

        if (!ai.isEnabled()) {
            model.addAttribute("error",
                "AI chưa được bật. Hãy kiểm tra GEMINI_API_KEY trong file .env hoặc Codespaces Secrets.");
            return "admin/ai-workspace";
        }

        try {
            List<InventoryProduct> products = inventory.overview();
            if ("SALE".equals(task)) {
                List<AiSaleSuggestion> suggestions = ai.recommendSales(safePrompt, products);
                session.setAttribute("AI_SALE_SUGGESTIONS", suggestions);
                model.addAttribute("saleSuggestions", suggestions);
                model.addAttribute("resultMessage", suggestions.isEmpty()
                    ? "AI chưa tìm thấy sản phẩm phù hợp để đề xuất sale. Hãy thử prompt khác hoặc kiểm tra dữ liệu tồn kho."
                    : "AI đã tạo " + suggestions.size() + " đề xuất. Bạn có thể chọn nhiều sản phẩm để sale đồng loạt hoặc xác nhận từng sản phẩm.");
            } else {
                String context = buildContext(task, products);
                String result = ai.generateAdminResponse(task, safePrompt, context);
                model.addAttribute("resultHtml", markdown.render(result));
            }
        } catch (IllegalStateException ex) {
            model.addAttribute("error", ex.getMessage());
        }
        model.addAttribute("inventoryCount", inventory.overview().size());
        return "admin/ai-workspace";
    }

    @PostMapping("/sale/ap-dung")
    public String applySale(@RequestParam int productId,
                            @RequestParam int discountPercent,
                            @RequestParam(defaultValue = "7") int durationDays,
                            HttpSession session,
                            RedirectAttributes flash) {
        try {
            AiSaleSuggestion approved = findSessionSuggestion(session, productId);
            if (approved == null) {
                throw new IllegalArgumentException(
                    "Sản phẩm không nằm trong danh sách AI vừa đề xuất. Hãy tạo lại đề xuất sale trước khi áp dụng."
                );
            }
            if (discountPercent < 5 || discountPercent > 60) {
                throw new IllegalArgumentException("Mức sale do Admin chọn phải nằm trong khoảng 5–60%.");
            }
            inventory.applyDiscount(productId, discountPercent, durationDays);
            removeSessionSuggestion(session, productId);
            flash.addFlashAttribute("message",
                "Admin đã chọn sale " + discountPercent + "% trong " + durationDays
                    + " ngày cho sản phẩm AI đề xuất. Giá gốc được giữ nguyên.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    /**
     * Applies selected AI-suggested products atomically. Admin chooses the final
     * percentage for each product; the AI recommendation is only the default.
     */
    @PostMapping("/sale/ap-dung-dong-loat")
    public String applySalesBulk(
            @RequestParam(name = "selectedProductIds", required = false) List<Integer> selectedProductIds,
            @RequestParam Map<String, String> formFields,
            @RequestParam(defaultValue = "7") int durationDays,
            HttpSession session,
            RedirectAttributes flash) {
        try {
            if (selectedProductIds == null || selectedProductIds.isEmpty()) {
                throw new IllegalArgumentException("Bạn chưa chọn sản phẩm nào để sale đồng loạt.");
            }

            Map<Integer, Integer> discounts = new LinkedHashMap<>();
            for (Integer productId : selectedProductIds) {
                if (productId == null || productId <= 0) {
                    throw new IllegalArgumentException("Mã sản phẩm được chọn không hợp lệ.");
                }
                AiSaleSuggestion approved = findSessionSuggestion(session, productId);
                if (approved == null) {
                    throw new IllegalArgumentException(
                        "Một sản phẩm không còn nằm trong danh sách AI đề xuất. Hãy tạo lại đề xuất sale."
                    );
                }

                final int discountPercent;
                try {
                    discountPercent = Integer.parseInt(formFields.getOrDefault(
                        "discountPercent_" + productId, ""));
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Hãy chọn phần trăm sale cho từng sản phẩm.");
                }
                if (discountPercent < 5 || discountPercent > 60) {
                    throw new IllegalArgumentException("Mức sale cho từng sản phẩm phải nằm trong khoảng 5–60%.");
                }
                if (discounts.putIfAbsent(productId, discountPercent) != null) {
                    throw new IllegalArgumentException("Danh sách có sản phẩm bị chọn trùng.");
                }
            }

            int applied = inventory.applyDiscounts(discounts, durationDays);
            discounts.keySet().forEach(id -> removeSessionSuggestion(session, id));
            flash.addFlashAttribute("message",
                "Đã áp dụng sale cho " + applied + " sản phẩm trong " + durationDays
                    + " ngày. AI gợi ý sản phẩm, còn Admin tự quyết định phần trăm giảm từng món.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/san-pham";
    }

    private AiSaleSuggestion findSessionSuggestion(HttpSession session, int productId) {
        Object stored = session.getAttribute("AI_SALE_SUGGESTIONS");
        if (!(stored instanceof List<?> proposals)) return null;
        return proposals.stream()
            .filter(AiSaleSuggestion.class::isInstance)
            .map(AiSaleSuggestion.class::cast)
            .filter(item -> item.productId() == productId)
            .findFirst()
            .orElse(null);
    }

    private void removeSessionSuggestion(HttpSession session, int productId) {
        Object stored = session.getAttribute("AI_SALE_SUGGESTIONS");
        if (!(stored instanceof List<?> proposals)) return;
        List<AiSaleSuggestion> remaining = proposals.stream()
            .filter(AiSaleSuggestion.class::isInstance)
            .map(AiSaleSuggestion.class::cast)
            .filter(item -> item.productId() != productId)
            .toList();
        if (remaining.isEmpty()) session.removeAttribute("AI_SALE_SUGGESTIONS");
        else session.setAttribute("AI_SALE_SUGGESTIONS", remaining);
    }

    private String buildContext(String task, List<InventoryProduct> products) {
        try {
            LocalDate today = LocalDate.now(BUSINESS_ZONE);
            Object revenue = statistics.revenueAiSnapshot("MONTH", today, null, "Tất cả danh mục");
            String inventoryJson = mapper.writeValueAsString(products);
            return "THỐNG KÊ DOANH THU THÁNG HIỆN TẠI:\n"
                + mapper.writeValueAsString(revenue)
                + "\nDỮ LIỆU TỒN KHO (hàng đã bán trong tháng liền trước):\n"
                + inventoryJson
                + "\nTASK: " + task;
        } catch (Exception ex) {
            throw new IllegalStateException("Không thể chuẩn bị dữ liệu tổng hợp cho AI.");
        }
    }

    private String defaultPrompt(String task) {
        return switch (task == null ? "" : task) {
            case "REPORT" -> "Phân tích doanh thu, đơn hàng và sản phẩm trong tháng hiện tại; nêu xu hướng và các hành động ưu tiên.";
            case "INVENTORY" -> "Kiểm tra tồn kho, liệt kê sản phẩm còn tồn nhưng không bán trong tháng trước, hàng sắp hết và cách xử lý.";
            case "SALE" -> "Đề xuất sale cho các sản phẩm còn tồn và không bán được trong tháng trước. Không đề xuất sale cho hàng sắp hết.";
            default -> "Phân tích tình hình cửa hàng từ dữ liệu được cung cấp và đề xuất các việc quản trị nên làm.";
        };
    }
}
