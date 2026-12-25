package vn.nextech.controller;

import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import vn.nextech.repository.OrderRepository;
import vn.nextech.service.ImageService;
import java.io.IOException;
import vn.nextech.model.CustomerAccount;
import vn.nextech.model.RegistrationForm;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.model.CustomerProfileForm;
import vn.nextech.model.ChangePasswordForm;
import vn.nextech.service.OrderService;
import vn.nextech.service.ProductReviewService;
import vn.nextech.service.ReturnRequestService;

import java.util.Objects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
public class CustomerAccountController {
    private final CustomerAccountService customers;
    private final OrderRepository orders;
    private final ImageService images;
    private final OrderService orderService;
    private final ProductReviewService productReviews;
    private final ReturnRequestService returnRequests;

    public CustomerAccountController(CustomerAccountService customers,
                                     OrderRepository orders, ImageService images,
                                     OrderService orderService, ProductReviewService productReviews,
                                     ReturnRequestService returnRequests) {
        this.customers = customers;
        this.orders = orders;
        this.images = images;
        this.orderService = orderService;
        this.productReviews = productReviews;
        this.returnRequests = returnRequests;
    }

    @GetMapping("/tai-khoan/dang-ky")
    public String registerForm(Model model) {
        model.addAttribute("registrationForm", new RegistrationForm());
        return "customer/register";
    }

    @PostMapping("/tai-khoan/dang-ky")
    public String register(@Valid @ModelAttribute("registrationForm") RegistrationForm form,
                           BindingResult errors) {
        if (form.getPassword() != null && form.getConfirmPassword() != null &&
                !Objects.equals(form.getPassword(), form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "mismatch", "Mật khẩu xác nhận không khớp");
        }
        if (errors.hasErrors()) return "customer/register";
        try {
            customers.register(form);
        } catch (IllegalArgumentException ex) {
            if (ex.getMessage().contains("Email"))
                errors.rejectValue("email", "duplicate", ex.getMessage());
            else
                errors.rejectValue("password", "invalid", ex.getMessage());
            return "customer/register";
        }
        return "redirect:/tai-khoan/dang-nhap?registered";
    }

    @GetMapping("/tai-khoan/dang-nhap")
    public String login(Authentication authentication) {
        if (isCustomer(authentication)) return "redirect:/tai-khoan";
        return "customer/login";
    }

    @GetMapping("/tai-khoan")
    public String profile(Authentication authentication, Model model) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        populateProfileModel(model, account);
        return "customer/profile";
    }

    @PostMapping("/tai-khoan/cap-nhat")
    public String updateProfile(@Valid @ModelAttribute("profileForm") CustomerProfileForm form,
                                BindingResult errors, Authentication authentication,
                                Model model, RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        if (errors.hasErrors()) {
            populateProfileModel(model, account);
            return "customer/profile";
        }
        try {
            customers.updateProfile(authentication.getName(), form.getFullName(),
                form.getPhone(), form.getBirthDate());
            flash.addFlashAttribute("message", "Đã cập nhật thông tin cá nhân.");
            return "redirect:/tai-khoan";
        } catch (IllegalArgumentException ex) {
            errors.reject("profile.invalid", ex.getMessage());
            populateProfileModel(model, account);
            return "customer/profile";
        }
    }

    @PostMapping("/tai-khoan/doi-mat-khau")
    public String changePassword(@Valid @ModelAttribute("changePasswordForm") ChangePasswordForm form,
                                 BindingResult errors, Authentication authentication,
                                 Model model, RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        if (form.getNewPassword() != null && form.getConfirmPassword() != null
                && !form.getNewPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "mismatch", "Mật khẩu xác nhận không khớp.");
        }
        if (errors.hasErrors()) {
            populateProfileModel(model, account);
            return "customer/profile";
        }
        try {
            customers.changePassword(authentication.getName(), form.getCurrentPassword(),
                form.getNewPassword(), form.getConfirmPassword());
            flash.addFlashAttribute("message", "Đã đổi mật khẩu thành công.");
            return "redirect:/tai-khoan";
        } catch (IllegalArgumentException ex) {
            errors.reject("password.invalid", ex.getMessage());
            populateProfileModel(model, account);
            return "customer/profile";
        }
    }

    private void populateProfileModel(Model model, CustomerAccount account) {
        model.addAttribute("fullName", account.fullName());
        model.addAttribute("email", account.email());
        model.addAttribute("phone", account.phone());
        model.addAttribute("birthDate", account.birthDate());
        model.addAttribute("createdAt", account.createdAt());
        model.addAttribute("avatarPath", account.avatarPath());
        model.addAttribute("orderCount", orders.findByAccount(account.id()).size());
        if (!model.containsAttribute("profileForm")) {
            CustomerProfileForm form = new CustomerProfileForm();
            form.setFullName(account.fullName());
            form.setPhone(account.phone());
            form.setBirthDate(account.birthDate());
            model.addAttribute("profileForm", form);
        }
        if (!model.containsAttribute("changePasswordForm")) {
            model.addAttribute("changePasswordForm", new ChangePasswordForm());
        }
    }

    @PostMapping("/tai-khoan/avatar")
    public String uploadAvatar(@RequestParam("file") MultipartFile file,
                               Authentication authentication, RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        try {
            String path = images.save(file);
            if (path == null) throw new IllegalArgumentException("Vui lòng chọn ảnh đại diện.");
            customers.updateAvatar(authentication.getName(), path);
            flash.addFlashAttribute("message", "Đã cập nhật ảnh đại diện.");
        } catch (IOException | IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan";
    }

    @GetMapping("/tai-khoan/don-hang")
    public String orderHistory(Authentication authentication, Model model) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        model.addAttribute("orders", orders.findByAccount(account.id()));
        return "customer/orders";
    }

    @GetMapping("/tai-khoan/don-hang/{id}")
    public String orderDetail(@PathVariable long id, Authentication authentication,
                              Model model, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        var order = orders.findOwnedByAccount(id, account.id()).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var orderLines = orders.lines(id);
        var orderReturnRequests = returnRequests.byOrder(id, account.id());

        model.addAttribute("order", order);
        model.addAttribute("lines", orderLines);
        model.addAttribute("history", orders.statusHistory(id));
        model.addAttribute("reviewedProductIds", productReviews.reviewedProductIds(id, account.id()));
        model.addAttribute("returnRequests", orderReturnRequests);

        if ("HOAN_TAT".equals(order.status())) {
            model.addAttribute("returnPolicy", returnRequests.policyForOrder(id, order.createdAt()));

            Map<Long, List<vn.nextech.model.ReturnRequest>> requestsByProduct = new HashMap<>();
            Map<Long, Integer> remainingQuantities = new HashMap<>();
            for (var line : orderLines) {
                requestsByProduct.computeIfAbsent(line.productId(), ignored -> new ArrayList<>());
                remainingQuantities.putIfAbsent(
                    line.productId(), returnRequests.remainingRequestQuantity(id, Math.toIntExact(line.productId()))
                );
            }
            for (var request : orderReturnRequests) {
                requestsByProduct.computeIfAbsent((long) request.productId(), ignored -> new ArrayList<>())
                    .add(request);
            }
            model.addAttribute("returnRequestsByProduct", requestsByProduct);
            model.addAttribute("remainingRequestQuantities", remainingQuantities);
        }
        return "customer/order-detail";
    }

    @PostMapping("/tai-khoan/don-hang/{id}/huy")
    public String cancelOrder(@PathVariable long id, Authentication authentication,
                              RedirectAttributes flash) {
        if (!isCustomer(authentication)) return "redirect:/tai-khoan/dang-nhap";
        CustomerAccount account = customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại"));
        try {
            orderService.cancelCustomerOrder(id, account.id());
            flash.addFlashAttribute("message", "Đơn hàng đã được hủy và tồn kho được cập nhật.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/don-hang/" + id;
    }

    private boolean isCustomer(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated() &&
            !(authentication instanceof AnonymousAuthenticationToken) &&
            authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()));
    }
}
