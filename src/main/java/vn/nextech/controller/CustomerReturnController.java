package vn.nextech.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerAccount;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.ReturnRequestService;

@Controller
public class CustomerReturnController {
    private final CustomerAccountService customers;
    private final ReturnRequestService requests;

    public CustomerReturnController(CustomerAccountService customers, ReturnRequestService requests) {
        this.customers = customers;
        this.requests = requests;
    }

    @PostMapping("/tai-khoan/don-hang/{id}/doi-tra")
    public String create(@PathVariable long id,
                         @RequestParam int productId,
                         @RequestParam int quantity,
                         @RequestParam String requestType,
                         @RequestParam String reason,
                         Authentication authentication,
                         RedirectAttributes flash) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream().noneMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority())))
            return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại."));
        try {
            requests.request(id, account.id(), productId, quantity, requestType, reason);
            flash.addFlashAttribute("message", "Đã gửi yêu cầu. Cửa hàng sẽ kiểm tra và phản hồi.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/don-hang/" + id;
    }
}
