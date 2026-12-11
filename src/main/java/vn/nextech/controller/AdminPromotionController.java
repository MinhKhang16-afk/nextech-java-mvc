package vn.nextech.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.service.PromotionService;

import java.time.LocalDateTime;

@Controller
@RequestMapping("/quan-tri/khuyen-mai")
public class AdminPromotionController {
    private final PromotionService promotions;

    public AdminPromotionController(PromotionService promotions) {
        this.promotions = promotions;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("campaigns", promotions.all());
        return "admin/promotions";
    }

    @PostMapping("/tao")
    public String create(
            @RequestParam String code,
            @RequestParam String name,
            @RequestParam String discountType,
            @RequestParam long discountValue,
            @RequestParam(defaultValue = "0") long minimumOrder,
            @RequestParam(defaultValue = "0") long maximumDiscount,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startsAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endsAt,
            @RequestParam(required = false) Integer usageLimit,
            @RequestParam(defaultValue = "1") int perCustomerLimit,
            RedirectAttributes flash) {
        try {
            promotions.create(code, name, discountType, discountValue, minimumOrder,
                maximumDiscount, startsAt, endsAt, usageLimit, perCustomerLimit);
            flash.addFlashAttribute("message", "Đã tạo chiến dịch khuyến mãi.");
        } catch (IllegalArgumentException | org.springframework.dao.DataIntegrityViolationException ex) {
            flash.addFlashAttribute("error", ex.getMessage() != null
                && ex.getMessage().toLowerCase(java.util.Locale.ROOT).contains("duplicate")
                ? "Mã khuyến mãi đã tồn tại." : ex.getMessage());
        }
        return "redirect:/quan-tri/khuyen-mai";
    }

    @PostMapping("/{id}/trang-thai")
    public String toggle(@PathVariable long id, @RequestParam boolean active,
                         RedirectAttributes flash) {
        try {
            promotions.setActive(id, active);
            flash.addFlashAttribute("message", "Đã cập nhật trạng thái chiến dịch.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/khuyen-mai";
    }
}
