package com.project.models;

import java.util.List;

public final class VinmarkPromotionQuote {
    public double subtotal;
    public double discount;
    public double total;
    public String code;
    public String signature;
    public boolean unavailableGifts;
    public List<Row> rows;

    public static final class Row {
        public String name;
        public int quantity;
        public boolean gift;
    }
}
