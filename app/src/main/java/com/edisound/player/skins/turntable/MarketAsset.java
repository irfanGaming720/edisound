package com.edisound.player.skins.turntable;

/**
 * Model representing a financial market asset for the Turntable Air Market Visualizer.
 * Ported 1:1 from Turntable Air (CD) data/marketAssets.ts (160 assets).
 */
public class MarketAsset {
    private final String id;
    private final String category; // 'Saham Indonesia', 'Saham Global', 'Cryptocurrency', 'Mata Uang Fiat'
    private final String ticker;
    private final String name;
    private final String baseCurrency;
    private final String iconFile;
    private final double defaultPrice;
    private final double priceInUsd;
    private final double change24hPercent;
    private final String flagEmoji;
    private double customPrice = -1.0;
    private double customPriceInUsd = -1.0;
    private boolean visible = true;

    public MarketAsset(String id, String category, String ticker, String name, String baseCurrency,
                       double defaultPrice, double change24hPercent, String flagEmoji) {
        this(id, category, ticker, name, baseCurrency, "", defaultPrice, defaultPrice, change24hPercent, flagEmoji);
    }

    public MarketAsset(String id, String category, String ticker, String name, String baseCurrency,
                       String iconFile, double defaultPrice, double priceInUsd,
                       double change24hPercent, String flagEmoji) {
        this.id = id;
        this.category = category;
        this.ticker = ticker;
        this.name = name;
        this.baseCurrency = baseCurrency;
        this.iconFile = iconFile != null ? iconFile : "";
        this.defaultPrice = defaultPrice;
        this.priceInUsd = priceInUsd;
        this.change24hPercent = change24hPercent;
        this.flagEmoji = flagEmoji;
    }

    public String getId() { return id; }
    public String getCategory() { return category; }
    public String getTicker() { return ticker; }
    public String getName() { return name; }
    public String getBaseCurrency() { return baseCurrency; }
    public String getIconFile() { return iconFile; }
    public boolean hasCustomPrice() { return customPrice > 0.0; }
    public double getOriginalDefaultPrice() { return defaultPrice; }
    public double getOriginalPriceInUsd() { return priceInUsd; }
    public double getDefaultPrice() { return hasCustomPrice() ? customPrice : defaultPrice; }
    public double getPriceInUsd() { return hasCustomPrice() ? customPriceInUsd : priceInUsd; }
    public void setCustomPrice(double nativePrice, double usdPrice) {
        if (nativePrice > 0.0) {
            this.customPrice = nativePrice;
            this.customPriceInUsd = (usdPrice > 0.0) ? usdPrice : nativePrice;
        }
    }
    public void clearCustomPrice() {
        this.customPrice = -1.0;
        this.customPriceInUsd = -1.0;
    }
    public double getChange24hPercent() { return change24hPercent; }
    public String getFlagEmoji() { return flagEmoji; }
    public boolean isVisible() { return visible; }
    public void setVisible(boolean visible) { this.visible = visible; }
}
