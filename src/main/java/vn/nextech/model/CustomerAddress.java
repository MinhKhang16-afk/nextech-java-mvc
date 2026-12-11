package vn.nextech.model;

import java.time.LocalDateTime;

public record CustomerAddress(
    long id,
    long accountId,
    String label,
    String recipientName,
    String phone,
    String address,
    boolean defaultAddress,
    LocalDateTime createdAt
) {}
