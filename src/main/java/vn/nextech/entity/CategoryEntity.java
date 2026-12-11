package vn.nextech.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "danh_muc")
public class CategoryEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "danh_muc_id")
    private Integer id;

    @Column(name = "ma_danh_muc", nullable = false, length = 30, unique = true)
    private String code;

    @Column(name = "ten_danh_muc", nullable = false, length = 100)
    private String name;

    @Column(name = "mo_ta", length = 255)
    private String description;

    @Column(name = "thu_tu", nullable = false)
    private Integer sortOrder;

    @Column(name = "trang_thai", nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "category", fetch = FetchType.LAZY)
    private List<ProductEntity> products = new ArrayList<>();

    protected CategoryEntity() {
    }

    public Integer getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public Integer getSortOrder() { return sortOrder; }
    public boolean isActive() { return active; }
    public List<ProductEntity> getProducts() { return products; }

    public void setCode(String code) { this.code = code; }
    public void setName(String name) { this.name = name; }
    public void setDescription(String description) { this.description = description; }
    public void setSortOrder(Integer sortOrder) { this.sortOrder = sortOrder; }
    public void setActive(boolean active) { this.active = active; }
}
