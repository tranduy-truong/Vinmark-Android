package com.project.models;

public final class VinmarkPayment {
    public String id;
    public Double totalPrice;
    public String orderStatus;
    public String paymentMethod;
    public String paymentStatus;
    public long serverTime;
    public boolean canRenew;
    public Transfer transfer;

    public static final class Transfer {
        public String qrCode;
        public String bankCode;
        public String accountNumber;
        public String accountName;
        public String description;
        public long expiresAt;
    }
}
