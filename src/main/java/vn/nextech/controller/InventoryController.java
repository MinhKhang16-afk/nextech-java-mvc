package vn.nextech.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.InventoryMovement;
import vn.nextech.service.InventoryManagementService;

@Controller
@RequestMapping("/quan-tri/kho")
public class InventoryController {
    private final JdbcTemplate jdbc;
    private final InventoryManagementService inventory;

    public InventoryController(JdbcTemplate jdbc, InventoryManagementService inventory) {
        this.jdbc = jdbc;
        this.inventory = inventory;
    }

    @GetMapping("/lich-su")
    public String history(Model model) {
        var inventoryProducts = inventory.overview();
        model.addAttribute("inventoryProducts", inventoryProducts);
        model.addAttribute("lowStockProducts", inventoryProducts.stream()
            .filter(vn.nextech.model.InventoryProduct::lowStock).toList());
        model.addAttribute("defectiveMovements", inventory.defectiveMovements());
        model.addAttribute("movements", jdbc.query("""
            SELECT * FROM lich_su_kho
            ORDER BY created_at DESC, lich_su_kho_id DESC
            LIMIT 300
            """, (rs, row) -> new InventoryMovement(
                rs.getLong("lich_su_kho_id"), rs.getInt("san_pham_id"),
                rs.getString("ma_san_pham"), rs.getString("ten_san_pham"),
                rs.getString("loai_bien_dong"), rs.getInt("so_luong"),
                rs.getInt("ton_truoc"), rs.getInt("ton_sau"),
                rs.getTimestamp("created_at").toLocalDateTime()
            )));
        return "admin/inventory-history";
    }

    @PostMapping("/san-pham/{id}/nhap-kho")
    public String restockProduct(@PathVariable int id,
                                 @RequestParam int quantity,
                                 RedirectAttributes flash) {
        try {
            inventory.restock(id, quantity);
            flash.addFlashAttribute("message",
                "Đã nhập thêm " + quantity + " sản phẩm vào kho. Lịch sử kho đã được cập nhật.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/kho/lich-su";
    }

    @PostMapping("/san-pham/{id}/loi/gui-xuong")
    public String sendToWorkshop(@PathVariable int id,
                                 @RequestParam int quantity,
                                 @RequestParam(required = false) String note,
                                 RedirectAttributes flash) {
        try {
            inventory.sendDefectiveToWorkshop(id, quantity, note);
            flash.addFlashAttribute("message",
                "Đã chuyển " + quantity + " sản phẩm lỗi đến xưởng. Tồn kho lỗi đã giảm tương ứng.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/kho/lich-su";
    }

    @PostMapping("/san-pham/{id}/loi/nhan-sua-chua")
    public String receiveRepaired(@PathVariable int id,
                                  @RequestParam int quantity,
                                  @RequestParam(required = false) String note,
                                  RedirectAttributes flash) {
        try {
            inventory.receiveRepairedFromWorkshop(id, quantity, note);
            flash.addFlashAttribute("message",
                "Đã nhập " + quantity + " sản phẩm sau sửa chữa vào tồn kho bán được.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/quan-tri/kho/lich-su";
    }

}
