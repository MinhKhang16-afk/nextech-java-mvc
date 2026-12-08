package vn.nextech.controller;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.nextech.model.CustomerAccount;
import vn.nextech.service.CustomerAccountService;
import vn.nextech.service.LoyaltyService;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

@Controller
public class LoyaltyController {
    private final CustomerAccountService customers;
    private final LoyaltyService loyalty;

    public LoyaltyController(CustomerAccountService customers, LoyaltyService loyalty) {
        this.customers = customers;
        this.loyalty = loyalty;
    }

    @GetMapping("/tai-khoan/diem-thuong")
    public String dashboard(Authentication authentication, Model model) {
        CustomerAccount account = currentAccount(authentication);
        var wallet = loyalty.wallet(account.id());
        boolean birthdayVoucherGranted =
            loyalty.issueBirthdayVoucherIfEligible(account.id(), account.birthDate());
        model.addAttribute("wallet", wallet);
        model.addAttribute("tierStatus", loyalty.tierStatus(account.id()));
        model.addAttribute("transactions", loyalty.transactions(account.id()));
        model.addAttribute("rewards", loyalty.rewardsForMember(account.id()));
        model.addAttribute("vouchers", loyalty.vouchers(account.id()));
        model.addAttribute("birthdayVoucherGranted", birthdayVoucherGranted);
        model.addAttribute("birthdayMissing", account.birthDate() == null);
        return "customer/loyalty";
    }

    @PostMapping("/tai-khoan/diem-thuong/doi-voucher")
    public String redeem(@RequestParam long rewardId, Authentication authentication,
                         RedirectAttributes flash) {
        CustomerAccount account = currentAccount(authentication);
        try {
            String code = loyalty.redeemReward(account.id(), rewardId);
            flash.addFlashAttribute("message", "Đổi voucher thành công. Mã của bạn: " + code);
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/tai-khoan/diem-thuong";
    }

    @GetMapping(value = "/tai-khoan/diem-thuong/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> memberQr(Authentication authentication) {
        CustomerAccount account = currentAccount(authentication);
        String payload = "NEXTECH-MEMBER:" + loyalty.wallet(account.id()).memberCode();
        try {
            return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(createQr(payload));
        } catch (WriterException | IOException ex) {
            throw new IllegalStateException("Không thể tạo mã QR thành viên.", ex);
        }
    }

    private CustomerAccount currentAccount(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("Bạn cần đăng nhập để truy cập ví điểm thưởng.");
        }
        return customers.findByEmail(authentication.getName())
            .orElseThrow(() -> new IllegalStateException("Tài khoản không tồn tại."));
    }

    private byte[] createQr(String payload) throws WriterException, IOException {
        int size = 360;
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 2);
        BitMatrix matrix = new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size, hints);
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        int dark = new Color(21, 56, 95).getRGB();
        int light = Color.WHITE.getRGB();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                image.setRGB(x, y, matrix.get(x, y) ? dark : light);
            }
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "PNG", output);
        return output.toByteArray();
    }
}
