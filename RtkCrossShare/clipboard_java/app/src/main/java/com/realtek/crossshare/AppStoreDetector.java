package com.realtek.crossshare;

import android.content.Context;

public class AppStoreDetector {

    public static final String GOOGLE_PLAY = "com.android.vending";
    public static final String TENCENT_APP_STORE = "com.tencent.android.qqdownloader";
    public static final String XIAOMI_APP_STORE = "com.xiaomi.market";
    public static final String HUAWEI_APP_GALLERY = "com.huawei.appmarket";
    public static final String OPPO_APP_STORE = "com.oppo.market";
    public static final String VIVO_APP_STORE = "com.vivo.appstore";
    public static final String SAMSUNG_APP_STORE = "com.samsung.android.appstore";

    private static final String TAG = "AppStoreDetector";

    public static String getStoreName(Context context) {
        String installerPackage = getInstallerPackageName(context);

        if (installerPackage == null) {
            return "unknown";
        }

        switch (installerPackage) {
            case GOOGLE_PLAY:
                return "google";
            case TENCENT_APP_STORE:
                return "tencent";
            case XIAOMI_APP_STORE:
                return "xiaomi";
            case HUAWEI_APP_GALLERY:
                return "huawei";
            case OPPO_APP_STORE:
                return "oppo";
            case VIVO_APP_STORE:
                return "vivo";
            case SAMSUNG_APP_STORE:
                return "samsung";
            default:
                return "other (" + installerPackage + ")";
        }
    }

    public static String getInstallerPackageName(Context context) {
        try {
            return context.getPackageManager().getInstallerPackageName(context.getPackageName());
        } catch (Exception e) {
            LogUtils.e(TAG, "get install package err: " + e.getMessage());
            e.printStackTrace();
            return null;
        }
    }

    public static String getDetailedSourceInfo(Context context) {
        String installer = getInstallerPackageName(context);

        if (installer == null) {
            return "unknown adb/other";
        }

        String storeName = getStoreName(context);
        return String.format("install: %s\npackage: %s", storeName, installer);
    }
}