package vn.nextech.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.service.ProductReviewService;

@Controller
@RequestMapping("/quan-tri/danh-gia")
public class AdminReviewController {
    private final ProductReviewService reviews;

    public AdminReviewController(ProductReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("reviews", reviews.pendingReviews());
        return "admin/reviews";
    }

    @PostMapping("/{id}/duyet")
    public String approve(@PathVariable long id, RedirectAttributes flash) {
        try {
            reviews.approve(id);
            flash.addFlashAttribute("message", "Đã duyệt đánh giá và cho phép hiển thị trên sản phẩm.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/danh-gia";
    }

    @PostMapping("/{id}/tu-choi")
    public String reject(@PathVariable long id,
                         @RequestParam(required = false) String note,
                         RedirectAttributes flash) {
        try {
            reviews.reject(id, note);
            flash.addFlashAttribute("message", "Đã từ chối đánh giá.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/danh-gia";
    }
}
