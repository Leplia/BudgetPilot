package org.budget.authservice.util;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Валюта страны и палитра аватаров — те же значения, что во фронте (src/utils/constants.ts). */
public final class CountryCurrencies {
    public static final String DEFAULT_CURRENCY = "USD";

    private static final Map<String, String> CURRENCY_BY_COUNTRY = Map.ofEntries(
            Map.entry("RU", "RUB"), Map.entry("BY", "BYN"), Map.entry("KZ", "KZT"), Map.entry("UZ", "UZS"),
            Map.entry("AM", "AMD"), Map.entry("GE", "GEL"), Map.entry("TR", "TRY"), Map.entry("AE", "AED"),
            Map.entry("TH", "THB"), Map.entry("CN", "CNY"), Map.entry("JP", "JPY"), Map.entry("US", "USD"),
            Map.entry("GB", "GBP"), Map.entry("DE", "EUR"), Map.entry("FR", "EUR"), Map.entry("IT", "EUR"),
            Map.entry("ES", "EUR"), Map.entry("NL", "EUR"), Map.entry("CZ", "CZK"), Map.entry("PL", "PLN"),
            Map.entry("RS", "RSD"), Map.entry("EG", "EGP"), Map.entry("VN", "VND"), Map.entry("IN", "INR"));

    private static final List<String> AVATAR_COLORS = List.of(
            "#4f46e5", "#0ea5e9", "#16a34a", "#f97316", "#ec4899", "#8b5cf6", "#14b8a6", "#ef4444");

    private static final SecureRandom RANDOM = new SecureRandom();

    private CountryCurrencies() {
    }

    public static String forCountry(String countryCode) {
        if (countryCode == null) {
            return DEFAULT_CURRENCY;
        }
        return CURRENCY_BY_COUNTRY.getOrDefault(countryCode.trim().toUpperCase(Locale.ROOT), DEFAULT_CURRENCY);
    }

    public static String randomAvatarColor() {
        return AVATAR_COLORS.get(RANDOM.nextInt(AVATAR_COLORS.size()));
    }
}
