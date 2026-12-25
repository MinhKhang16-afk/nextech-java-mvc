package vn.nextech.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerCareForm;
import vn.nextech.repository.CustomerCareRepository;
import vn.nextech.repository.OrderRepository;
import vn.nextech.service.CustomerCareService;

@Controller
@RequestMapping("/quan-tri/cham-soc-khach-hang")
public class CustomerCareController {
    private final CustomerCareRepository cases;
    private final CustomerCareService service;
    private final OrderRepository orders;

    public CustomerCareController(CustomerCareRepository cases, CustomerCareService service, OrderRepository orders) {
        this.cases = cases;
        this.service = service;
        this.orders = orders;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("cases", cases.findAll());
        return "admin/customer-care";
    }

    @GetMapping("/tao")
    public String createForm(@RequestParam long orderId, Model model) {
        var order = orders.get(orderId);
        if (!"HOAN_TAT".equals(order.status()))
            model.addAttribute("error", "Chỉ đơn hàng đã hoàn tất mới được lập phiếu đổi, trả hoặc bảo hành.");
        model.addAttribute("order", order);
        model.addAttribute("lines", orders.lines(orderId));
        model.addAttribute("products", cases.activeProductsInStock());
        model.addAttribute("careForm", new CustomerCareForm());
        return "admin/customer-care-form";
    }

    @PostMapping("/tao")
    public String create(@RequestParam long orderId,
            @ModelAttribute("careForm") CustomerCareForm form, RedirectAttributes flash) {
        try {
            long caseId = service.create(orderId, form);
            flash.addFlashAttribute("message", "Đã lập phiếu xử lý khách hàng.");
            return "redirect:/quan-tri/cham-soc-khach-hang/" + caseId;
        } catch (IllegalArgumentException | ArithmeticException ex) {
            flash.addFlashAttribute("error", ex.getMessage() == null ? "Dữ liệu phiếu không hợp lệ." : ex.getMessage());
            return "redirect:/quan-tri/cham-soc-khach-hang/tao?orderId=" + orderId;
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        var careCase = cases.findById(id).orElseThrow(
            () -> new IllegalArgumentException("Không tìm thấy phiếu xử lý."));
        model.addAttribute("careCase", careCase);
        model.addAttribute("nextWarrantyStatus", nextWarrantyStatus(careCase.status()));
        return "admin/customer-care-detail";
    }

    @PostMapping("/{id}/xac-nhan")
    public String confirm(@PathVariable long id, RedirectAttributes flash) {
        try {
            service.confirmReturnOrExchange(id);
            flash.addFlashAttribute("message", "Đã xác nhận phiếu đổi/trả hàng.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/cham-soc-khach-hang/" + id;
    }

    @PostMapping("/{id}/trang-thai")
    public String updateWarrantyStatus(@PathVariable long id, @RequestParam String status,
            RedirectAttributes flash) {
        try {
            service.advanceWarranty(id, status);
            flash.addFlashAttribute("message", "Đã cập nhật tiến trình bảo hành.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/cham-soc-khach-hang/" + id;
    }

    private String nextWarrantyStatus(String current) {
        return switch (current) {
            case "TIEP_NHAN" -> "DANG_CHUYEN_XUONG";
            case "DANG_CHUYEN_XUONG" -> "DANG_SUA_CHUA";
            case "DANG_SUA_CHUA" -> "DA_SUA_XONG";
            case "DA_SUA_XONG" -> "CHO_KHACH_NHAN";
            case "CHO_KHACH_NHAN" -> "DA_TRA_KHACH";
            default -> null;
        };
    }
}
