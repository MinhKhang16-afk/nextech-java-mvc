package vn.nextech.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import vn.nextech.repository.ShopRepository;
import vn.nextech.service.WishlistService;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.ProductReviewService;
import org.springframework.security.core.Authentication;

@Controller
public class ShopController {
    private final ShopRepository shop;
    private final WishlistService wishlist;
    private final CustomerAccountService customers;
    private final ProductReviewService productReviews;

    public ShopController(ShopRepository shop, WishlistService wishlist,
                          CustomerAccountService customers, ProductReviewService productReviews) {
        this.shop = shop;
        this.wishlist = wishlist;
        this.customers = customers;
        this.productReviews = productReviews;
    }
    @GetMapping("/")
    public String home(Model m){m.addAttribute("featured",shop.featured());return "home";}
    @GetMapping("/san-pham")
    public String products(
            @RequestParam(required = false, name = "danh_muc") Integer category,
            @RequestParam(required = false, name = "q") String q,
            @RequestParam(required = false, name = "sap_xep") String sort,
            @RequestParam(required = false, name = "gia_tu") Long minPrice,
            @RequestParam(required = false, name = "gia_den") Long maxPrice,
            @RequestParam(defaultValue = "0") int page,
            Model m) {
        if (q != null && q.length() > 100) q = q.substring(0, 100);
        if (minPrice != null && minPrice < 0) minPrice = null;
        if (maxPrice != null && maxPrice < 0) maxPrice = null;
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            Long swap = minPrice;
            minPrice = maxPrice;
            maxPrice = swap;
        }
        if (sort == null || !java.util.Set.of("", "gia-tang", "gia-giam", "ten").contains(sort)) {
            sort = "";
        }
        int pageSize = 12;
        long total = shop.countSearch(category, q, minPrice, maxPrice);
        int totalPages = Math.max(1, (int) Math.ceil(total / (double) pageSize));
        int currentPage = Math.max(0, Math.min(page, totalPages - 1));
        m.addAttribute("products", shop.searchPage(category, q, sort,
            minPrice, maxPrice, pageSize, currentPage * pageSize));
        m.addAttribute("selectedCategory", category);
        m.addAttribute("query", q == null ? "" : q);
        m.addAttribute("sort", sort);
        m.addAttribute("minPrice", minPrice);
        m.addAttribute("maxPrice", maxPrice);
        m.addAttribute("currentPage", currentPage);
        m.addAttribute("totalPages", totalPages);
        m.addAttribute("totalProducts", total);
        return "products";
    }
    @GetMapping("/san-pham/{id}")
    public String detail(@PathVariable int id, Authentication authentication, Model m) {
        m.addAttribute("product", shop.activeById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        boolean isWishlisted = false;
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()))) {
            isWishlisted = customers.findByEmail(authentication.getName())
                .map(account -> wishlist.contains(account.id(), id)).orElse(false);
        }
        m.addAttribute("isWishlisted", isWishlisted);
        m.addAttribute("reviewSummary", productReviews.summaryForProduct(id));
        m.addAttribute("productReviews", productReviews.approvedForProduct(id));
        return "detail";
    }
    @GetMapping("/dang-nhap")
    public String login(){return "login";}
}
