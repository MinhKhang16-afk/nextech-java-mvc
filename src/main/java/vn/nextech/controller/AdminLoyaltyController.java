package vn.nextech.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.service.LoyaltyService;

@Controller
@RequestMapping("/quan-tri/tich-diem")
public class AdminLoyaltyController {
    private final LoyaltyService loyalty;

    public AdminLoyaltyController(LoyaltyService loyalty) {
        this.loyalty = loyalty;
    }

    @GetMapping
    public String scanner() {
        return "admin/loyalty-scan";
    }

    @PostMapping
    public String award(@RequestParam String memberCode,
                        @RequestParam String invoiceCode,
                        @RequestParam long amount,
                        @RequestParam(required = false) String description,
                        RedirectAttributes flash) {
        try {
            long points = loyalty.awardAtStore(memberCode, invoiceCode, amount, description);
            flash.addFlashAttribute("message",
                "Đã cộng " + points + " điểm thành công. Mã hóa đơn chỉ được ghi nhận một lần.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/tich-diem";
    }
}
