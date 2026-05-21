package com.biedronkabot.model;

public class Offer {
    private final String name;
    private final String price;
    private final String oldPrice;
    private final String discount;
    private final String validUntil;
    private final String url;

    public Offer(String name, String price, String oldPrice, String discount, String validUntil) {
        this(name, price, oldPrice, discount, validUntil, null);
    }

    public Offer(String name, String price, String oldPrice, String discount, String validUntil, String url) {
        this.name = name;
        this.price = price;
        this.oldPrice = oldPrice;
        this.discount = discount;
        this.validUntil = validUntil;
        this.url = url;
    }

    public String getName()       { return name; }
    public String getPrice()      { return price; }
    public String getOldPrice()   { return oldPrice; }
    public String getDiscount()   { return discount; }
    public String getValidUntil() { return validUntil; }
    public String getUrl()        { return url; }
}
