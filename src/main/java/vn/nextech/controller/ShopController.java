package vn.nextech.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import vn.nextech.model.Product;
import vn.nextech.repository.ShopRepository;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.JpaCatalogQueryService;
import vn.nextech.service.ProductReviewService;
import vn.nextech.service.WishlistService;

@Controller
public class ShopController {
    private static final int PAGE_SIZE = 12;

    private final ShopRepository shop;
    private final WishlistService wishlist;
    private final CustomerAccountService customers;
    private final ProductReviewService productReviews;
    private final JpaCatalogQueryService jpaCatalog;

    public ShopController(ShopRepository shop, WishlistService wishlist,
                          CustomerAccountService customers, ProductReviewService productReviews,
                          JpaCatalogQueryService jpaCatalog) {
        this.shop = shop;
        this.wishlist = wishlist;
        this.customers = customers;
        this.productReviews = productReviews;
        this.jpaCatalog = jpaCatalog;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("featured", shop.featured());
        return "home";
    }

    @GetMapping("/san-pham")
    public String products(
            @RequestParam(required = false, name = "danh_muc") Integer category,
            @RequestParam(required = false, name = "q") String keyword,
            @RequestParam(required = false, name = "sap_xep") String sort,
            @RequestParam(required = false, name = "gia_tu") Long minPrice,
            @RequestParam(required = false, name = "gia_den") Long maxPrice,
            @RequestParam(defaultValue = "0") int page,
            Model model) {

        if (keyword != null && keyword.length() > 100) {
            keyword = keyword.substring(0, 100);
        }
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

        Sort pageableSort = switch (sort) {
            case "gia-tang" -> Sort.by(Sort.Order.asc("currentPrice"), Sort.Order.desc("id"));
            case "gia-giam" -> Sort.by(Sort.Order.desc("currentPrice"), Sort.Order.desc("id"));
            case "ten" -> Sort.by(Sort.Order.asc("name"));
            default -> Sort.by(Sort.Order.desc("featured"), Sort.Order.desc("id"));
        };

        int requestedPage = Math.max(0, page);
        Pageable pageable = PageRequest.of(requestedPage, PAGE_SIZE, pageableSort);
        Page<Product> result = jpaCatalog.search(keyword, category, minPrice, maxPrice, pageable);

        int totalPages = Math.max(1, result.getTotalPages());
        int currentPage = Math.min(requestedPage, totalPages - 1);
        if (currentPage != requestedPage) {
            result = jpaCatalog.search(keyword, category, minPrice, maxPrice,
                    PageRequest.of(currentPage, PAGE_SIZE, pageableSort));
        }

        model.addAttribute("products", result.getContent());
        model.addAttribute("selectedCategory", category);
        model.addAttribute("query", keyword == null ? "" : keyword);
        model.addAttribute("sort", sort);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("totalPages", totalPages);
        model.addAttribute("totalProducts", result.getTotalElements());
        return "products";
    }

    @GetMapping("/san-pham/{id}")
    public String detail(@PathVariable int id, Authentication authentication, Model model) {
        model.addAttribute("product", shop.activeById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));

        boolean isWishlisted = false;
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getAuthorities().stream()
                    .anyMatch(authority -> "ROLE_CUSTOMER".equals(authority.getAuthority()))) {
            isWishlisted = customers.findByEmail(authentication.getName())
                    .map(account -> wishlist.contains(account.id(), id)).orElse(false);
        }

        model.addAttribute("isWishlisted", isWishlisted);
        model.addAttribute("reviewSummary", productReviews.summaryForProduct(id));
        model.addAttribute("productReviews", productReviews.approvedForProduct(id));
        return "detail";
    }

    @GetMapping("/dang-nhap")
    public String login() {
        return "login";
    }
}
