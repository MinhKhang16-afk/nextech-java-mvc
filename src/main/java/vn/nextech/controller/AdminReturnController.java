package vn.nextech.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.service.ReturnRequestService;

@Controller
@RequestMapping("/quan-tri/doi-tra")
public class AdminReturnController {
    private final ReturnRequestService requests;

    public AdminReturnController(ReturnRequestService requests) {
        this.requests = requests;
    }

    @GetMapping
    public String list(Model model) {
        var allRequests = requests.allAdmin();
        java.util.Set<Long> warrantyOneToOneRequestIds = new java.util.HashSet<>();
        for (var request : allRequests) {
            if (requests.warrantyOneToOneEligible(request)) {
                warrantyOneToOneRequestIds.add(request.id());
            }
        }
        model.addAttribute("requests", allRequests);
        model.addAttribute("warrantyOneToOneRequestIds", warrantyOneToOneRequestIds);
        return "admin/returns";
    }

    @PostMapping("/{id}/duyet")
    public String approve(@PathVariable long id, @RequestParam(required = false) String note,
                          RedirectAttributes flash) {
        return perform(id, flash, () -> requests.approve(id, note), "Đã duyệt yêu cầu.");
    }

    @PostMapping("/{id}/tu-choi")
    public String reject(@PathVariable long id, @RequestParam(required = false) String note,
                         RedirectAttributes flash) {
        return perform(id, flash, () -> requests.reject(id, note), "Đã từ chối yêu cầu.");
    }

    @PostMapping("/{id}/nhan-hang")
    public String receive(@PathVariable long id,
                          @RequestParam String stockDisposition,
                          @RequestParam(required = false) String note,
                          RedirectAttributes flash) {
        return perform(id, flash, () -> requests.confirmReceived(id, stockDisposition, note),
            "Đã xác nhận tiếp nhận sản phẩm và cập nhật đúng kho hàng.");
    }

    @PostMapping("/{id}/hoan-tien")
    public String refund(@PathVariable long id, @RequestParam(required = false) String note,
                         RedirectAttributes flash) {
        try {
            long amount = requests.markRefunded(id, note);
            flash.addFlashAttribute("message",
                "Đã ghi nhận hoàn tiền " + String.format(java.util.Locale.forLanguageTag("vi-VN"), "%,d", amount)
                + " ₫. Doanh thu ròng đã giảm đúng số tiền hoàn.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/doi-tra";
    }

    @PostMapping("/{id}/doi-hang")
    public String exchange(@PathVariable long id, @RequestParam(required = false) String note,
                           RedirectAttributes flash) {
        return perform(id, flash, () -> requests.markExchanged(id, note),
            "Đã ghi nhận đổi hàng.");
    }

    @PostMapping("/{id}/gui-xuong")
    public String sendWarrantyToWorkshop(@PathVariable long id, @RequestParam String note,
                                         RedirectAttributes flash) {
        return perform(id, flash, () -> requests.sendWarrantyToWorkshop(id, note),
            "Đã chuyển sản phẩm bảo hành đến xưởng.");
    }

    @PostMapping("/{id}/xuong-sua-xong")
    public String markWarrantyRepaired(@PathVariable long id, @RequestParam String note,
                                       RedirectAttributes flash) {
        return perform(id, flash, () -> requests.markWarrantyRepaired(id, note),
            "Đã ghi nhận xưởng sửa chữa xong và kiểm tra sản phẩm.");
    }

    @PostMapping("/{id}/tra-khach")
    public String returnWarrantyToCustomer(@PathVariable long id, @RequestParam String note,
                                           RedirectAttributes flash) {
        return perform(id, flash, () -> requests.returnWarrantyToCustomer(id, note),
            "Đã xác nhận bàn giao sản phẩm bảo hành lại cho khách.");
    }

    private String perform(long id, RedirectAttributes flash, Runnable action, String success) {
        try {
            action.run();
            flash.addFlashAttribute("message", success);
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/doi-tra";
    }
}
