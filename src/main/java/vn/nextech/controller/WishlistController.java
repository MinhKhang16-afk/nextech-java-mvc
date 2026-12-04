package vn.nextech.controller;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerAccount;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.WishlistService;

@Controller
public class WishlistController {
    private final CustomerAccountService customers;
    private final WishlistService wishlist;

    public WishlistController(CustomerAccountService customers, WishlistService wishlist) {
        this.customers = customers;
        this.wishlist = wishlist;
    }

    @GetMapping("/tai-khoan/yeu-thich")
    public String list(Authentication authentication, Model model) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        model.addAttribute("products", wishlist.findProducts(account(authentication).id()));
        return "customer/wishlist";
    }

    @PostMapping("/tai-khoan/yeu-thich/{productId}/them")
    public String add(@PathVariable int productId, Authentication authentication,
                      RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        try {
            wishlist.add(account(authentication).id(), productId);
            flash.addFlashAttribute("message", "Đã thêm sản phẩm vào danh sách yêu thích.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/san-pham/" + productId;
    }

    @PostMapping("/tai-khoan/yeu-thich/{productId}/xoa")
    public String remove(@PathVariable int productId, Authentication authentication,
                         RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        wishlist.remove(account(authentication).id(), productId);
        flash.addFlashAttribute("message", "Đã xóa sản phẩm khỏi danh sách yêu thích.");
        return "redirect:/tai-khoan/yeu-thich";
    }

    private CustomerAccount account(Authentication authentication) {
        return customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại."));
    }

    private boolean isCustomer(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken)
            && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_CUSTOMER".equals(authority.getAuthority()));
    }
}
