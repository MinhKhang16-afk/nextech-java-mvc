package vn.nextech.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.nextech.model.CustomerAddress;
import vn.nextech.model.CustomerAddressForm;
import vn.nextech.repository.CustomerAddressRepository;

import java.util.List;
import java.util.Optional;

@Service
public class CustomerAddressService {
    private static final int MAX_ADDRESSES = 10;
    private final CustomerAddressRepository addresses;

    public CustomerAddressService(CustomerAddressRepository addresses) {
        this.addresses = addresses;
    }

    public List<CustomerAddress> findByAccount(long accountId) {
        return addresses.findByAccount(accountId);
    }

    public Optional<CustomerAddress> findOwned(long addressId, long accountId) {
        return addresses.findOwned(addressId, accountId);
    }

    @Transactional
    public void add(long accountId, CustomerAddressForm form) {
        if (accountId <= 0) throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        if (addresses.countByAccount(accountId) >= MAX_ADDRESSES) {
            throw new IllegalArgumentException("Mỗi tài khoản chỉ lưu tối đa 10 địa chỉ.");
        }
        String label = clean(form.getLabel());
        String recipient = clean(form.getRecipientName());
        String phone = clean(form.getPhone());
        String address = clean(form.getAddress());
        if (label.isBlank() || recipient.isBlank() || phone.isBlank() || address.isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ thông tin địa chỉ.");
        }
        boolean makeDefault = form.isDefaultAddress() || addresses.countByAccount(accountId) == 0;
        if (makeDefault) addresses.clearDefault(accountId);
        addresses.insert(accountId, label, recipient, phone, address, makeDefault);
    }

    @Transactional
    public void setDefault(long addressId, long accountId) {
        if (addresses.findOwned(addressId, accountId).isEmpty()) {
            throw new IllegalArgumentException("Không tìm thấy địa chỉ của tài khoản.");
        }
        addresses.clearDefault(accountId);
        if (addresses.setDefault(addressId, accountId) != 1) {
            throw new IllegalArgumentException("Không thể đặt địa chỉ mặc định.");
        }
    }

    @Transactional
    public void delete(long addressId, long accountId) {
        CustomerAddress current = addresses.findOwned(addressId, accountId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy địa chỉ của tài khoản."));
        if (addresses.deleteOwned(addressId, accountId) != 1) {
            throw new IllegalArgumentException("Không thể xóa địa chỉ.");
        }
        if (current.defaultAddress()) {
            addresses.firstAddressId(accountId).ifPresent(id -> {
                addresses.clearDefault(accountId);
                addresses.setDefault(id, accountId);
            });
        }
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
