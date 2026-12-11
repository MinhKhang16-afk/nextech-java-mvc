package vn.nextech.controller;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;

import org.springframework.validation.BindingResult;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import vn.nextech.model.CheckoutForm;
import vn.nextech.model.CustomerAddress;
import vn.nextech.model.OrderReceipt;

import vn.nextech.service.CartService;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.OrderService;
import vn.nextech.service.VietQrService;
import vn.nextech.service.CustomerAddressService;
import vn.nextech.service.LoyaltyService;

@Controller
public class CheckoutController {

    private final CartService cart;
    private final OrderService orders;
    private final CustomerAccountService customers;
    private final VietQrService vietQr;
    private final CustomerAddressService addressBook;
    private final LoyaltyService loyalty;

    public CheckoutController(
            CartService cart,
            OrderService orders,
            CustomerAccountService customers,
            VietQrService vietQr,
            CustomerAddressService addressBook,
            LoyaltyService loyalty) {

        this.cart = cart;
        this.orders = orders;
        this.customers = customers;
        this.vietQr = vietQr;
        this.addressBook = addressBook;
        this.loyalty = loyalty;
    }

    @GetMapping("/dat-hang")
    public String form(
            HttpSession session,
            Model model,
            Authentication authentication) {

        if (cart.items(session).isEmpty()) {
            return "redirect:/gio-hang";
        }

        CheckoutForm checkout = new CheckoutForm();
        Long accountId = customerAccountId(authentication);
        if (accountId != null) {
            customers.findByEmail(authentication.getName()).ifPresent(account -> {
                checkout.setFullName(account.fullName());
                checkout.setEmail(account.email());
                checkout.setPhone(account.phone());
            });
            addressBook.findByAccount(accountId).stream()
                .filter(CustomerAddress::defaultAddress)
                .findFirst()
                .ifPresent(address -> {
                    checkout.setSavedAddressId(address.id());
                    checkout.setFullName(address.recipientName());
                    checkout.setPhone(address.phone());
                    checkout.setAddress(address.address());
                });
        }

        model.addAttribute("checkoutForm", checkout);
        populate(model, session, accountId);
        return "checkout";
    }

    private void populate(Model model, HttpSession session, Long accountId) {
        model.addAttribute("items", cart.items(session));
        model.addAttribute("total", cart.total(session));
        model.addAttribute("savedAddresses",
            accountId == null ? java.util.List.of() : addressBook.findByAccount(accountId));
        model.addAttribute("memberCheckout", accountId != null);
        model.addAttribute("availableVouchers",
            accountId == null ? java.util.List.of() : loyalty.availableVouchers(accountId));
    }

    private Long customerAccountId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication.getAuthorities().stream()
                    .noneMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()))) {
            return null;
        }
        return customers.findByEmail(authentication.getName())
            .map(vn.nextech.model.CustomerAccount::id).orElse(null);
    }

    @PostMapping("/dat-hang")
    public String place(
            @Valid @ModelAttribute("checkoutForm") CheckoutForm form,
            BindingResult errors,
            HttpSession session,
            Model model,
            RedirectAttributes flash,
            Authentication authentication) {

        if (cart.items(session).isEmpty()) {
            return "redirect:/gio-hang";
        }

        Long accountId = customerAccountId(authentication);
        if (form.getSavedAddressId() != null) {
            CustomerAddress saved = accountId == null ? null
                : addressBook.findOwned(form.getSavedAddressId(), accountId).orElse(null);
            if (saved == null) {
                model.addAttribute("checkoutError", "Địa chỉ đã chọn không hợp lệ. Vui lòng chọn lại.");
                populate(model, session, accountId);
                return "checkout";
            }
            // Use the address stored on the server; do not trust edited values from the browser.
            form.setFullName(saved.recipientName());
            form.setPhone(saved.phone());
            form.setAddress(saved.address());
        }

        if (form.getFullName() == null || form.getFullName().isBlank()) {
            errors.rejectValue("fullName", "required", "Hãy nhập họ tên");
        }
        if (form.getPhone() == null || !form.getPhone().matches("[0-9+ .()\\\\-]{9,20}")) {
            errors.rejectValue("phone", "invalid", "Số điện thoại không hợp lệ");
        }
        if (form.getAddress() == null || form.getAddress().isBlank()) {
            errors.rejectValue("address", "required", "Hãy nhập địa chỉ giao hàng");
        }
        if (errors.hasErrors()) {
            populate(model, session, accountId);
            return "checkout";
        }

        form.setFullName(form.getFullName().trim());
        form.setPhone(form.getPhone().trim());
        form.setAddress(form.getAddress().trim());
        String method = form.getPaymentMethod();

        if (!"COD".equals(method)
                && !"CHUYEN_KHOAN".equals(method)) {

            model.addAttribute(
                "checkoutError",
                "Phương thức thanh toán không hợp lệ"
            );

            populate(model, session, accountId);
            return "checkout";
        }

        if ("CHUYEN_KHOAN".equals(method)
                && !vietQr.isConfigured()) {

            model.addAttribute(
                "checkoutError",
                "Thông tin Vietcombank chưa được cấu hình đầy đủ"
            );

            populate(model, session, accountId);
            return "checkout";
        }

        try {

            OrderReceipt receipt = orders.place(
                form,
                cart.values(session),
                accountId
            );

            cart.clear(session);

            flash.addFlashAttribute(
                "orderCode",
                receipt.code()
            );

            flash.addFlashAttribute(
                "orderTotal",
                receipt.total()
            );
            flash.addFlashAttribute("orderSubtotal", receipt.subtotal());
            flash.addFlashAttribute("orderDiscount", receipt.discount());
            flash.addFlashAttribute("appliedVoucherCode", receipt.voucherCode());
            String promotionCode = form.getPromotionCode() == null
                ? "" : form.getPromotionCode().trim().toUpperCase(java.util.Locale.ROOT);
            flash.addFlashAttribute("appliedPromotionCode",
                promotionCode.isBlank() ? null : promotionCode);

            flash.addFlashAttribute(
                "paymentMethod",
                receipt.paymentMethod()
            );

            if ("CHUYEN_KHOAN".equals(receipt.paymentMethod())) {

                flash.addFlashAttribute(
                    "qrUrl",
                    vietQr.createQrUrl(
                        receipt.total(),
                        receipt.code()
                    )
                );

                flash.addFlashAttribute(
                    "bankAccount",
                    vietQr.getBankAccount()
                );

                flash.addFlashAttribute(
                    "bankAccountName",
                    vietQr.getBankAccountName()
                );
            }

            return "redirect:/dat-hang/thanh-cong";

        } catch (IllegalArgumentException | ArithmeticException ex) {

            model.addAttribute(
                "checkoutError",
                ex.getMessage()
            );

            populate(model, session, accountId);

            return "checkout";
        }
    }

    @GetMapping("/dat-hang/thanh-cong")
    public String success(Model model) {

        if (!model.containsAttribute("orderCode")) {
            return "redirect:/";
        }

        return "success";
    }
}