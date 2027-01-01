package com.edisound.player.skins.turntable;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Repository of 160 financial assets and 50 currency exchange rates loaded from assets/market_assets.json.
 * Ported 1:1 from Turntable Air data/marketAssets.ts.
 */
public class MarketAssetsData {

    public static final String CAT_IDX = "Saham Indonesia";
    public static final String CAT_GLOBAL = "Saham Global";
    public static final String CAT_CRYPTO = "Cryptocurrency";
    public static final String CAT_FOREX = "Mata Uang Fiat";

    private static final String PREF_MARKET = "edisound_ta_market_prefs";
    private static final String KEY_HIDDEN_IDS = "hidden_asset_ids";
    private static final String KEY_TARGET_CURRENCY = "target_currency";
    private static final String KEY_CUSTOM_PRICES_JSON = "custom_asset_prices_json";

    private static List<MarketAsset> sAllAssets = null;
    private static final Map<String, Double> sUsdRates = new LinkedHashMap<String, Double>();
    private static final Map<String, CurrencyInfo> sCurrencyMeta = new LinkedHashMap<String, CurrencyInfo>();
    private static final LruCache<String, Bitmap> sIconCache = new LruCache<String, Bitmap>(64);
    private static final DecimalFormatSymbols SYMBOLS_ID;
    private static final DecimalFormatSymbols SYMBOLS_US;
    private static final Map<String, DecimalFormat> sFormatCache = new LinkedHashMap<String, DecimalFormat>();

    static {
        SYMBOLS_ID = new DecimalFormatSymbols(new Locale("id", "ID"));
        SYMBOLS_ID.setGroupingSeparator('.');
        SYMBOLS_ID.setDecimalSeparator(',');
        SYMBOLS_US = new DecimalFormatSymbols(Locale.US);
    }

    public static class CurrencyInfo {
        public final String code;
        public final String name;
        public final String symbol;
        public final int decimals;

        public CurrencyInfo(String code, String name, String symbol, int decimals) {
            this.code = code;
            this.name = name;
            this.symbol = symbol;
            this.decimals = decimals;
        }
    }

    public static synchronized void ensureLoaded(Context context) {
        if (sAllAssets != null && !sAllAssets.isEmpty()) return;
        sAllAssets = new ArrayList<MarketAsset>();
        sUsdRates.clear();
        sCurrencyMeta.clear();

        if (context != null) {
            try {
                InputStream is = context.getAssets().open("market_assets.json");
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int len;
                while ((len = is.read(buf)) != -1) {
                    bos.write(buf, 0, len);
                }
                is.close();
                String jsonStr = new String(bos.toByteArray(), "UTF-8");
                JSONObject root = new JSONObject(jsonStr);

                JSONObject ratesObj = root.optJSONObject("usdRates");
                if (ratesObj != null) {
                    Iterator<String> keys = ratesObj.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        sUsdRates.put(k, ratesObj.optDouble(k, 1.0));
                    }
                }

                JSONObject metaObj = root.optJSONObject("currencyMeta");
                if (metaObj != null) {
                    Iterator<String> keys = metaObj.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        JSONObject m = metaObj.optJSONObject(k);
                        if (m != null) {
                            sCurrencyMeta.put(k, new CurrencyInfo(
                                    k,
                                    m.optString("name", k),
                                    m.optString("symbol", k),
                                    m.optInt("decimals", 2)
                            ));
                        }
                    }
                }

                JSONArray arr = root.optJSONArray("assets");
                if (arr != null) {
                    SharedPreferences sp = context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE);
                    String hiddenCsv = sp.getString(KEY_HIDDEN_IDS, "");
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        String id = o.optString("id");
                        String cat = o.optString("category");
                        String ticker = o.optString("ticker");
                        String name = o.optString("name");
                        String baseCur = o.optString("baseCurrency", "USD");
                        String icon = o.optString("icon", "");
                        double defPrice = o.optDouble("defaultPrice", 1.0);
                        double priceUsd = o.optDouble("priceInUsd", 1.0);
                        String code = deriveBadgeCode(cat, baseCur, ticker);
                        MarketAsset asset = new MarketAsset(id, cat, ticker, name, baseCur, icon, defPrice, priceUsd, 0.0, code);
                        if (!hiddenCsv.isEmpty() && hiddenCsv.contains("|" + id + "|")) {
                            asset.setVisible(false);
                        }
                        sAllAssets.add(asset);
                    }
                }
            } catch (Throwable t) {
                // Fallback below if asset read fails
            }
        }

        if (sAllAssets.isEmpty()) {
            loadFallbackAssets();
        }
        if (sUsdRates.isEmpty()) {
            sUsdRates.put("USD", 1.0);
            sUsdRates.put("IDR", 18264.0);
            sUsdRates.put("EUR", 0.90969);
            sUsdRates.put("JPY", 159.5315);
            sUsdRates.put("GBP", 0.758865);
        }
        applySavedCustomPrices(context);
    }

    private static String deriveBadgeCode(String category, String baseCur, String ticker) {
        if (CAT_IDX.equals(category)) return "ID";
        if (CAT_CRYPTO.equals(category)) return "CR";
        if (baseCur != null && baseCur.length() >= 2) return baseCur.substring(0, 2);
        return "GL";
    }

    private static void loadFallbackAssets() {
        sAllAssets.add(new MarketAsset("IDX_BBCA", CAT_IDX, "IDX:BBCA", "Bank Central Asia Tbk.", "IDR", "IDX_BBCA.png", 5600.0, 0.3066141, 0.0, "ID"));
        sAllAssets.add(new MarketAsset("IDX_BBRI", CAT_IDX, "IDX:BBRI", "Bank Rakyat Indonesia (Persero) Tbk.", "IDR", "IDX_BBRI.png", 3100.0, 0.1697328, 0.0, "ID"));
        sAllAssets.add(new MarketAsset("GLOB_AAPL", CAT_GLOBAL, "AAPL", "Apple Inc.", "USD", "AAPL.png", 228.28, 228.28, 0.0, "US"));
        sAllAssets.add(new MarketAsset("CRY_BTC", CAT_CRYPTO, "BTC", "Bitcoin", "USD", "BTC.png", 97850.0, 97850.0, 0.0, "CR"));
    }

    public static List<MarketAsset> getAllAssets() {
        if (sAllAssets == null) {
            sAllAssets = new ArrayList<MarketAsset>();
            loadFallbackAssets();
        }
        return sAllAssets;
    }

    public static List<MarketAsset> getAssetsByCategory(String category, boolean onlyVisible) {
        List<MarketAsset> all = getAllAssets();
        List<MarketAsset> filtered = new ArrayList<MarketAsset>();
        for (int i = 0; i < all.size(); i++) {
            MarketAsset a = all.get(i);
            if (a != null && a.getCategory().equalsIgnoreCase(category)) {
                if (!onlyVisible || a.isVisible()) {
                    filtered.add(a);
                }
            }
        }
        return filtered;
    }

    public static List<MarketAsset> getAssetsByCategory(String category) {
        return getAssetsByCategory(category, true);
    }

    public static void saveVisibility(Context context) {
        if (context == null || sAllAssets == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sAllAssets.size(); i++) {
            MarketAsset a = sAllAssets.get(i);
            if (a != null && !a.isVisible()) {
                sb.append("|").append(a.getId()).append("|");
            }
        }
        context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE)
                .edit().putString(KEY_HIDDEN_IDS, sb.toString()).commit();
    }

    public static String getSavedTargetCurrency(Context context) {
        if (context == null) return "IDR";
        return context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE)
                .getString(KEY_TARGET_CURRENCY, "IDR");
    }

    public static void saveTargetCurrency(Context context, String code) {
        if (context == null || code == null) return;
        context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE)
                .edit().putString(KEY_TARGET_CURRENCY, code).commit();
    }

    private static double computeUsdPrice(MarketAsset asset, double nativePrice) {
        if (asset == null || nativePrice <= 0.0) return nativePrice;
        double origDef = asset.getOriginalDefaultPrice();
        double origUsd = asset.getOriginalPriceInUsd();
        if (origDef > 0.0 && origUsd > 0.0) {
            return nativePrice * (origUsd / origDef);
        }
        Double baseRate = sUsdRates.get(asset.getBaseCurrency());
        if (baseRate != null && baseRate > 0.0) {
            return nativePrice / baseRate;
        }
        return nativePrice;
    }

    private static double convertOriginalPrice(MarketAsset asset, String targetCurrency) {
        if (asset == null) return 0.0;
        if (targetCurrency == null || targetCurrency.equalsIgnoreCase(asset.getBaseCurrency())) {
            return asset.getOriginalDefaultPrice();
        }
        double usdPrice = asset.getOriginalPriceInUsd();
        if (usdPrice <= 0.0) {
            Double baseRate = sUsdRates.get(asset.getBaseCurrency());
            usdPrice = (baseRate != null && baseRate > 0.0)
                    ? (asset.getOriginalDefaultPrice() / baseRate)
                    : asset.getOriginalDefaultPrice();
        }
        Double targetRate = sUsdRates.get(targetCurrency);
        if (targetRate == null || targetRate <= 0.0) return asset.getOriginalDefaultPrice();
        return usdPrice * targetRate;
    }

    private static void applySavedCustomPrices(Context context) {
        if (context == null || sAllAssets == null) return;
        try {
            SharedPreferences sp = context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE);
            String json = sp.getString(KEY_CUSTOM_PRICES_JSON, "");
            if (json == null || json.trim().isEmpty()) return;
            JSONObject obj = new JSONObject(json);
            for (int i = 0; i < sAllAssets.size(); i++) {
                MarketAsset a = sAllAssets.get(i);
                if (a != null && obj.has(a.getId())) {
                    double cp = obj.optDouble(a.getId(), -1.0);
                    if (cp > 0.0 && !Double.isNaN(cp) && !Double.isInfinite(cp)) {
                        a.setCustomPrice(cp, computeUsdPrice(a, cp));
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    public static synchronized void setAssetCustomPriceInCurrency(Context context, MarketAsset asset, double priceInCurrency, String currencyCode) {
        if (asset == null || priceInCurrency <= 0.0 || Double.isNaN(priceInCurrency) || Double.isInfinite(priceInCurrency)) {
            return;
        }
        double nativePrice;
        if (currencyCode == null || currencyCode.equalsIgnoreCase(asset.getBaseCurrency())) {
            nativePrice = priceInCurrency;
        } else {
            double origInTarget = convertOriginalPrice(asset, currencyCode);
            double origDef = asset.getOriginalDefaultPrice();
            if (origInTarget > 0.0 && origDef > 0.0) {
                nativePrice = origDef * (priceInCurrency / origInTarget);
            } else {
                Double targetRate = sUsdRates.get(currencyCode);
                Double baseRate = sUsdRates.get(asset.getBaseCurrency());
                if (targetRate != null && targetRate > 0.0 && baseRate != null && baseRate > 0.0) {
                    nativePrice = (priceInCurrency / targetRate) * baseRate;
                } else {
                    nativePrice = priceInCurrency;
                }
            }
        }
        double usdPrice = computeUsdPrice(asset, nativePrice);
        asset.setCustomPrice(nativePrice, usdPrice);
        if (context != null) {
            try {
                SharedPreferences sp = context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE);
                String raw = sp.getString(KEY_CUSTOM_PRICES_JSON, "{}");
                JSONObject obj = (raw != null && !raw.trim().isEmpty()) ? new JSONObject(raw) : new JSONObject();
                obj.put(asset.getId(), nativePrice);
                sp.edit().putString(KEY_CUSTOM_PRICES_JSON, obj.toString()).commit();
            } catch (Throwable ignored) {}
        }
    }

    public static synchronized void resetAssetCustomPrice(Context context, MarketAsset asset) {
        if (asset == null) return;
        asset.clearCustomPrice();
        if (context != null) {
            try {
                SharedPreferences sp = context.getSharedPreferences(PREF_MARKET, Context.MODE_PRIVATE);
                String raw = sp.getString(KEY_CUSTOM_PRICES_JSON, "{}");
                JSONObject obj = (raw != null && !raw.trim().isEmpty()) ? new JSONObject(raw) : new JSONObject();
                obj.remove(asset.getId());
                sp.edit().putString(KEY_CUSTOM_PRICES_JSON, obj.toString()).commit();
            } catch (Throwable ignored) {}
        }
    }

    public static String formatEditableNumber(double val) {
        if (Double.isNaN(val) || Double.isInfinite(val) || val <= 0.0) return "0";
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        DecimalFormat df = new DecimalFormat("0.######", symbols);
        return df.format(val);
    }

    public static List<String> getAllCurrencyCodes() {
        List<String> list = new ArrayList<String>(sUsdRates.keySet());
        if (list.isEmpty()) {
            list.add("USD");
            list.add("IDR");
            list.add("EUR");
            list.add("JPY");
            list.add("GBP");
        }
        return list;
    }

    public static CurrencyInfo getCurrencyInfo(String code) {
        CurrencyInfo info = sCurrencyMeta.get(code);
        if (info != null) return info;
        return new CurrencyInfo(code, code, code, 2);
    }

    public static double convertAssetPrice(MarketAsset asset, String targetCurrency) {
        if (asset == null) return 0.0;
        if (targetCurrency == null || targetCurrency.equalsIgnoreCase(asset.getBaseCurrency())) {
            return asset.getDefaultPrice();
        }
        double usdPrice = asset.getPriceInUsd();
        if (usdPrice <= 0) {
            Double baseRate = sUsdRates.get(asset.getBaseCurrency());
            usdPrice = (baseRate != null && baseRate > 0) ? (asset.getDefaultPrice() / baseRate) : asset.getDefaultPrice();
        }
        Double targetRate = sUsdRates.get(targetCurrency);
        if (targetRate == null || targetRate <= 0) return asset.getDefaultPrice();
        return usdPrice * targetRate;
    }

    public static synchronized String formatCurrencyValue(double val, String currencyCode) {
        if (Double.isNaN(val) || Double.isInfinite(val)) val = 0.0;
        CurrencyInfo info = getCurrencyInfo(currencyCode);
        int decimals = info.decimals;
        if (val > 0 && val < 1.0) decimals = 4;

        boolean useId = "IDR".equals(currencyCode) || "EUR".equals(currencyCode);
        int minDec = 0;
        if (decimals > 0) {
            minDec = ("IDR".equals(currencyCode) && val >= 10.0) ? 0 : Math.min(2, decimals);
        }
        boolean stripIdrFrac = "IDR".equals(currencyCode) && val >= 100.0 && Math.abs(val - Math.round(val)) < 0.01;
        int maxDec = stripIdrFrac ? 0 : decimals;
        if (minDec > maxDec) minDec = maxDec;

        String cacheKey = (useId ? "ID:" : "US:") + minDec + ":" + maxDec;
        DecimalFormat df = sFormatCache.get(cacheKey);
        if (df == null) {
            StringBuilder pattern = new StringBuilder("#,##0");
            if (maxDec > 0) {
                pattern.append('.');
                for (int i = 0; i < maxDec; i++) {
                    pattern.append(i < minDec ? '0' : '#');
                }
            }
            df = new DecimalFormat(pattern.toString(), useId ? SYMBOLS_ID : SYMBOLS_US);
            df.setMaximumFractionDigits(maxDec);
            df.setMinimumFractionDigits(minDec);
            sFormatCache.put(cacheKey, df);
        }
        return df.format(val);
    }

    public static String formatPrice(MarketAsset asset) {
        if (asset == null) return "0";
        return formatCurrencyValue(asset.getDefaultPrice(), asset.getBaseCurrency()) + " " + asset.getBaseCurrency();
    }

    public static void clearIconCache() {
        sIconCache.evictAll();
    }

    public static Bitmap loadAssetIcon(Context context, MarketAsset asset) {
        if (context == null || asset == null || asset.getIconFile().isEmpty()) return null;
        String key = asset.getIconFile();
        Bitmap cached = sIconCache.get(key);
        if (cached != null && !cached.isRecycled()) return cached;
        try {
            InputStream is = context.getAssets().open("market_icons/" + key);
            Bitmap bm = BitmapFactory.decodeStream(is);
            is.close();
            if (bm != null) {
                sIconCache.put(key, bm);
            }
            return bm;
        } catch (Throwable t) {
            return null;
        }
    }
}
