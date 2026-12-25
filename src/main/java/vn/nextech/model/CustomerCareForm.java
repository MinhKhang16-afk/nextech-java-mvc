package vn.nextech.model;

public class CustomerCareForm {
    private String type = "DOI_HANG";
    private int productId;
    private int quantity = 1;
    private Integer replacementProductId;
    private boolean restockReturnedProduct;
    private String reason;

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public int getProductId() { return productId; }
    public void setProductId(int productId) { this.productId = productId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public Integer getReplacementProductId() { return replacementProductId; }
    public void setReplacementProductId(Integer replacementProductId) { this.replacementProductId = replacementProductId; }
    public boolean isRestockReturnedProduct() { return restockReturnedProduct; }
    public void setRestockReturnedProduct(boolean restockReturnedProduct) { this.restockReturnedProduct = restockReturnedProduct; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
