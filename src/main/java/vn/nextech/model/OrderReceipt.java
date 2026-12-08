package vn.nextech.model;

public record OrderReceipt(
    String code,
    long subtotal,
    long discount,
    long total,
    String paymentMethod,
    String voucherCode
) {}
