package vn.nextech.service;

import org.springframework.stereotype.Service;
import vn.nextech.model.Product;
import vn.nextech.repository.ShopRepository;
import vn.nextech.repository.WishlistRepository;

import java.util.List;
import java.util.Optional;

@Service
public class WishlistService {
    private final WishlistRepository wishlist;
    private final ShopRepository products;

    public WishlistService(WishlistRepository wishlist, ShopRepository products) {
        this.wishlist = wishlist;
        this.products = products;
    }

    public boolean contains(long accountId, int productId) {
        return wishlist.contains(accountId, productId);
    }

    public List<Product> findProducts(long accountId) {
        return wishlist.findProductIds(accountId).stream()
            .map(products::activeById)
            .flatMap(Optional::stream)
            .toList();
    }

    public void add(long accountId, int productId) {
        if (accountId <= 0) throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        products.activeById(productId)
            .orElseThrow(() -> new IllegalArgumentException("Sản phẩm không còn kinh doanh."));
        wishlist.add(accountId, productId);
    }

    public void remove(long accountId, int productId) {
        if (accountId <= 0) throw new IllegalArgumentException("Tài khoản không hợp lệ.");
        wishlist.remove(accountId, productId);
    }
}
