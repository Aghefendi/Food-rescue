package com.foodrescue.app.bags.domain;

import com.foodrescue.app.auth.domain.User;
import com.foodrescue.app.stores.domain.Store;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "surprise_bag_batches")
public class SurpriseBagBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(length = 500)
    private String description;

    @Column(name = "estimated_retail_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal estimatedRetailValue;

    @Column(name = "sale_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal salePrice;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(name = "stock_total", nullable = false)
    private int stockTotal;

    @Column(name = "reserved_qty", nullable = false)
    private int reservedQty;

    @Column(name = "redeemed_qty", nullable = false)
    private int redeemedQty;

    @Column(name = "cancelled_qty", nullable = false)
    private int cancelledQty;

    @Column(name = "pickup_start_at", nullable = false)
    private OffsetDateTime pickupStartAt;

    @Column(name = "pickup_end_at", nullable = false)
    private OffsetDateTime pickupEndAt;

    @Column(name = "sale_end_at", nullable = false)
    private OffsetDateTime saleEndAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private BatchStatus status;

    @Column(name = "food_safety_disclaimer", nullable = false, length = 500)
    private String foodSafetyDisclaimer;

    @Column(name = "allergen_note", length = 500)
    private String allergenNote;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by", insertable = false, updatable = false)
    private User creator;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Store getStore() {
        return store;
    }

    public void setStore(Store store) {
        this.store = store;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getEstimatedRetailValue() {
        return estimatedRetailValue;
    }

    public void setEstimatedRetailValue(BigDecimal estimatedRetailValue) {
        this.estimatedRetailValue = estimatedRetailValue;
    }

    public BigDecimal getSalePrice() {
        return salePrice;
    }

    public void setSalePrice(BigDecimal salePrice) {
        this.salePrice = salePrice;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getStockTotal() {
        return stockTotal;
    }

    public void setStockTotal(int stockTotal) {
        this.stockTotal = stockTotal;
    }

    public int getReservedQty() {
        return reservedQty;
    }

    public void setReservedQty(int reservedQty) {
        this.reservedQty = reservedQty;
    }

    public int getRedeemedQty() {
        return redeemedQty;
    }

    public void setRedeemedQty(int redeemedQty) {
        this.redeemedQty = redeemedQty;
    }

    public int getCancelledQty() {
        return cancelledQty;
    }

    public void setCancelledQty(int cancelledQty) {
        this.cancelledQty = cancelledQty;
    }

    public OffsetDateTime getPickupStartAt() {
        return pickupStartAt;
    }

    public void setPickupStartAt(OffsetDateTime pickupStartAt) {
        this.pickupStartAt = pickupStartAt;
    }

    public OffsetDateTime getPickupEndAt() {
        return pickupEndAt;
    }

    public void setPickupEndAt(OffsetDateTime pickupEndAt) {
        this.pickupEndAt = pickupEndAt;
    }

    public OffsetDateTime getSaleEndAt() {
        return saleEndAt;
    }

    public void setSaleEndAt(OffsetDateTime saleEndAt) {
        this.saleEndAt = saleEndAt;
    }

    public BatchStatus getStatus() {
        return status;
    }

    public void setStatus(BatchStatus status) {
        this.status = status;
    }

    public String getFoodSafetyDisclaimer() {
        return foodSafetyDisclaimer;
    }

    public void setFoodSafetyDisclaimer(String foodSafetyDisclaimer) {
        this.foodSafetyDisclaimer = foodSafetyDisclaimer;
    }

    public String getAllergenNote() {
        return allergenNote;
    }

    public void setAllergenNote(String allergenNote) {
        this.allergenNote = allergenNote;
    }

    public Long getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Long createdBy) {
        this.createdBy = createdBy;
    }

    public User getCreator() {
        return creator;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
