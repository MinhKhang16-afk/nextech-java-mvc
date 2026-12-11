package vn.nextech.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import vn.nextech.model.InventoryMovement;

@Controller
@RequestMapping("/quan-tri/kho")
public class InventoryController {
    private final JdbcTemplate jdbc;

    public InventoryController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/lich-su")
    public String history(Model model) {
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
}
