package vn.nextech.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerAccount;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.ProductReviewService;

@Controller
public class ProductReviewController {
    private final CustomerAccountService customers;
    private final ProductReviewService reviews;

    public ProductReviewController(CustomerAccountService customers, ProductReviewService reviews) {
        this.customers = customers;
        this.reviews = reviews;
    }

    @PostMapping("/tai-khoan/don-hang/{orderId}/danh-gia/{productId}")
    public String submit(@PathVariable long orderId,
                        @PathVariable long productId,
                        @RequestParam int rating,
                        @RequestParam String title,
                        @RequestParam String content,
                        Authentication authentication,
                        RedirectAttributes flash) {
        if (!isCustomer(authentication)) {
            return "redirect:/tai-khoan/dang-nhap";
        }
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại."));
        try {
            reviews.submit(account.id(), orderId, productId, rating, title, content);
            flash.addFlashAttribute("message",
                "Đã gửi đánh giá. Nội dung sẽ hiển thị sau khi quản trị viên duyệt.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/don-hang/" + orderId;
    }

    private boolean isCustomer(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken)
            && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CUSTOMER".equals(authority.getAuthority()));
    }
}
