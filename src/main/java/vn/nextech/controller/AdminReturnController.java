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
        model.addAttribute("requests", requests.allAdmin());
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
                          @RequestParam(defaultValue = "false") boolean restock,
                          @RequestParam(required = false) String note,
                          RedirectAttributes flash) {
        return perform(id, flash, () -> requests.confirmReceived(id, restock, note),
            restock ? "Đã xác nhận nhận hàng và nhập lại kho." : "Đã xác nhận nhận hàng.");
    }

    @PostMapping("/{id}/hoan-tien")
    public String refund(@PathVariable long id, @RequestParam(required = false) String note,
                         RedirectAttributes flash) {
        return perform(id, flash, () -> requests.markRefunded(id, note),
            "Đã ghi nhận Admin xác nhận hoàn tiền thủ công.");
    }

    @PostMapping("/{id}/doi-hang")
    public String exchange(@PathVariable long id, @RequestParam(required = false) String note,
                           RedirectAttributes flash) {
        return perform(id, flash, () -> requests.markExchanged(id, note),
            "Đã ghi nhận đổi hàng.");
    }

    @PostMapping("/{id}/hoan-tat-bao-hanh")
    public String completeWarranty(@PathVariable long id,
                                   @RequestParam(required = false) String note,
                                   RedirectAttributes flash) {
        return perform(id, flash, () -> requests.markWarrantyCompleted(id, note),
            "Đã ghi nhận hoàn tất bảo hành.");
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
