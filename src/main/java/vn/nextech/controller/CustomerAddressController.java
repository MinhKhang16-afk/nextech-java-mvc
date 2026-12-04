package vn.nextech.controller;

import jakarta.validation.Valid;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerAccount;
import vn.nextech.model.CustomerAddressForm;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.CustomerAddressService;

@Controller
public class CustomerAddressController {
    private final CustomerAccountService customers;
    private final CustomerAddressService addresses;

    public CustomerAddressController(CustomerAccountService customers,
                                     CustomerAddressService addresses) {
        this.customers = customers;
        this.addresses = addresses;
    }

    @GetMapping("/tai-khoan/dia-chi")
    public String list(Authentication authentication, Model model) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = account(authentication);
        model.addAttribute("addresses", addresses.findByAccount(account.id()));
        model.addAttribute("addressForm", new CustomerAddressForm());
        return "customer/addresses";
    }

    @PostMapping("/tai-khoan/dia-chi")
    public String add(@Valid @ModelAttribute("addressForm") CustomerAddressForm form,
                      BindingResult errors, Authentication authentication,
                      Model model, RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = account(authentication);
        if (errors.hasErrors()) {
            model.addAttribute("addresses", addresses.findByAccount(account.id()));
            return "customer/addresses";
        }
        try {
            addresses.add(account.id(), form);
            flash.addFlashAttribute("message", "Đã lưu địa chỉ giao hàng.");
            return "redirect:/tai-khoan/dia-chi";
        } catch (IllegalArgumentException ex) {
            errors.reject("address.invalid", ex.getMessage());
            model.addAttribute("addresses", addresses.findByAccount(account.id()));
            return "customer/addresses";
        }
    }

    @PostMapping("/tai-khoan/dia-chi/{id}/mac-dinh")
    public String setDefault(@PathVariable long id, Authentication authentication,
                             RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        try {
            addresses.setDefault(id, account(authentication).id());
            flash.addFlashAttribute("message", "Đã đặt địa chỉ mặc định.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/dia-chi";
    }

    @PostMapping("/tai-khoan/dia-chi/{id}/xoa")
    public String delete(@PathVariable long id, Authentication authentication,
                         RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        try {
            addresses.delete(id, account(authentication).id());
            flash.addFlashAttribute("message", "Đã xóa địa chỉ giao hàng.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/dia-chi";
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
