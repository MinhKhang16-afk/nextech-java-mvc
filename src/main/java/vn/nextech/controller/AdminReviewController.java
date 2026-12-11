package vn.nextech.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.service.ProductReviewService;

import java.util.List;

@Controller
@RequestMapping("/quan-tri/danh-gia")
public class AdminReviewController {
    private static final Logger log = LoggerFactory.getLogger(AdminReviewController.class);

    private static final String SCHEMA_MISSING_MESSAGE =
        "Chưa tìm thấy bảng danh_gia_san_pham. Hãy sao lưu database rồi chạy file " +
        "sql/upgrade_product_reviews.sql trong Codespaces để bật chức năng kiểm duyệt.";

    private final ProductReviewService reviews;

    public AdminReviewController(ProductReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping
    public String list(Model model) {
        try {
            model.addAttribute("reviews", reviews.pendingReviews());
        } catch (BadSqlGrammarException ex) {
            if (!isReviewTableMissing(ex)) {
                throw ex;
            }
            log.warn("Product review table is missing; showing migration guidance to admin.");
            model.addAttribute("reviews", List.of());
            model.addAttribute("reviewSchemaMissing", true);
        }
        return "admin/reviews";
    }

    @PostMapping("/{id}/duyet")
    public String approve(@PathVariable long id, RedirectAttributes flash) {
        try {
            reviews.approve(id);
            flash.addFlashAttribute("message",
                "Đã duyệt đánh giá và cho phép hiển thị trên sản phẩm.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        } catch (BadSqlGrammarException ex) {
            if (!isReviewTableMissing(ex)) {
                throw ex;
            }
            flash.addFlashAttribute("error", SCHEMA_MISSING_MESSAGE);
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
        } catch (BadSqlGrammarException ex) {
            if (!isReviewTableMissing(ex)) {
                throw ex;
            }
            flash.addFlashAttribute("error", SCHEMA_MISSING_MESSAGE);
        }
        return "redirect:/quan-tri/danh-gia";
    }

    private boolean isReviewTableMissing(BadSqlGrammarException ex) {
        Throwable cause = ex;
        while (cause != null) {
            String message = cause.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase(java.util.Locale.ROOT);
                if (normalized.contains("danh_gia_san_pham")
                        && (normalized.contains("doesn't exist")
                            || normalized.contains("does not exist")
                            || normalized.contains("42s02"))) {
                    return true;
                }
            }
            cause = cause.getCause();
        }
        return false;
    }
}
