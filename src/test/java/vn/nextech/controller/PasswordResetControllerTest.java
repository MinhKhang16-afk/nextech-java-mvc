package vn.nextech.controller;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import vn.nextech.service.PasswordResetService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class PasswordResetControllerTest {

    @Test
    void buildsResetLinkOnlyFromConfiguredPublicBaseUrl() {
        PasswordResetService resets = mock(PasswordResetService.class);
        when(resets.isMailEnabled()).thenReturn(true);
        PasswordResetController controller =
            new PasswordResetController(resets, "https://shop.example.vn/");

        String result = controller.requestReset(
            "customer@example.vn", new RedirectAttributesModelMap());

        assertEquals("redirect:/tai-khoan/quen-mat-khau?sent", result);
        verify(resets).requestReset(
            "customer@example.vn",
            "https://shop.example.vn/tai-khoan/dat-lai-mat-khau");
    }

    @Test
    void refusesToSendResetLinkWhenPublicBaseUrlIsMissing() {
        PasswordResetService resets = mock(PasswordResetService.class);
        when(resets.isMailEnabled()).thenReturn(true);
        PasswordResetController controller =
            new PasswordResetController(resets, "");

        String result = controller.requestReset(
            "customer@example.vn", new RedirectAttributesModelMap());

        assertEquals("redirect:/tai-khoan/quen-mat-khau", result);
        verify(resets, never()).requestReset(anyString(), anyString());
    }
}
