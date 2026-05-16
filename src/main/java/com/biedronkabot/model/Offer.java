package com.biedronkabot.model;

public class Offer {
    private final String name;
    private final String price;
    private final String oldPrice;
    private final String discount;
    private final String validUntil;

    public Offer(String name, String price, String oldPrice, String discount, String validUntil) {
        this.name = name;
        this.price = price;
        this.oldPrice = oldPrice;
        this.discount = discount;
        this.validUntil = validUntil;
    }

    public String getName()       { return name; }
    public String getPrice()      { return price; }
    public String getOldPrice()   { return oldPrice; }
    public String getDiscount()   { return discount; }
    public String getValidUntil() { return validUntil; }
}
