package com.foodrescue.app.auth.service;

public final class PhoneUtils {

    private PhoneUtils() {}

    public static String normalize(String phone) {
        return phone == null ? "" : phone.replace(" ", "").trim();
    }

    public static String mask(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 4) + "****" + phone.substring(phone.length() - 2);
    }
}
