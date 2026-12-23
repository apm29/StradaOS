package com.stradaos.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;

/**
 * 国内导航 App 桥接（高德车机版 / 高德地图手机版 / 百度地图）。
 *
 * 无需任何第三方 SDK 或 API Key，纯标准 Intent / URI 协议调起，兼容 Android 4.1+。
 * 传入的坐标为标准 WGS-84 时，自动通过 {@link GeoCN#wgsToGcj} 转为 GCJ-02 后再以 dev=0 交给高德，
 * 避免不同版本高德车机版对 dev=1 处理不一致导致的终点偏移。
 */
final class AmapBridge {
    private AmapBridge() { }

    static final String PKG_AMAP_AUTO = "com.autonavi.amapauto";
    static final String PKG_AMAP_PHONE = "com.autonavi.minimap";
    static final String PKG_BAIDU = "com.baidu.BaiduMap";

    /** 查找已安装的高德包名（车机版优先，其次手机版）。 */
    static String amapPkg(Context c) {
        try {
            PackageManager pm = c.getPackageManager();
            if (pm.getLaunchIntentForPackage(PKG_AMAP_AUTO) != null) return PKG_AMAP_AUTO;
            if (pm.getLaunchIntentForPackage(PKG_AMAP_PHONE) != null) return PKG_AMAP_PHONE;
        } catch (Throwable ignored) { }
        return null;
    }

    static boolean isAmapPkg(String pkg) {
        return PKG_AMAP_AUTO.equals(pkg) || PKG_AMAP_PHONE.equals(pkg);
    }

    /** 直接打开高德地图首页（无目的地）。 */
    static boolean viewMap(Context c) {
        String p = amapPkg(c);
        if (p == null) return false;
        return viewMap(c, p);
    }

    static boolean viewMap(Context c, String pkg) {
        if (pkg == null) return false;
        String src = "sourceApplication=" + enc("StradaOS");
        String sc = scheme(pkg);
        if (send(c, pkg, sc + "viewMap?" + src)) return true;
        if (send(c, pkg, sc + "viewMap/?" + src)) return true;
        return open(c, pkg);
    }

    /** 把 WGS-84 终点交给高德开始路径规划/导航；无坐标时退回打开地图页。 */
    static boolean route(Context c, Nav.Place p) {
        String pkg = amapPkg(c);
        if (pkg == null) return false;
        if (p == null || (p.lat == 0 && p.lon == 0)) return viewMap(c, pkg);

        // 先转为 GCJ-02 并以 dev=0 传入，兼容所有新老版本高德车机版
        double[] gcj = GeoCN.wgsToGcj(p.lat, p.lon);
        double dlat = gcj[0], dlon = gcj[1];

        String src = "sourceApplication=" + enc("StradaOS");
        String name = enc(p.name != null && p.name.length() > 0 ? p.name : "目的地");
        String sc = scheme(pkg);
        String tail = "&dlat=" + dlat + "&dlon=" + dlon + "&dname=" + name + "&dev=0&t=0";

        if (send(c, pkg, sc + "route/plan/?" + src + tail)) return true;
        if (send(c, pkg, sc + "route/plan?" + src + tail)) return true;
        if (send(c, pkg, sc + "navi?" + src + "&poiname=" + name + "&lat=" + dlat + "&lon=" + dlon + "&dev=0&style=2")) return true;
        if (send(c, pkg, sc + "viewMap?" + src + "&poiname=" + name + "&lat=" + dlat + "&lon=" + dlon + "&dev=0")) return true;
        return open(c, pkg);
    }

    private static String scheme(String pkg) {
        return PKG_AMAP_AUTO.equals(pkg) ? "amapuri://" : "androidamap://";
    }

    private static String enc(String s) {
        try { return Uri.encode(s); } catch (Throwable e) { return s; }
    }

    private static boolean send(Context c, String pkg, String uri) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
            i.setPackage(pkg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            c.startActivity(i);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean open(Context c, String pkg) {
        try {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) return false;
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            c.startActivity(i);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
