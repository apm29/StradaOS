package com.stradaos.launcher;

import java.util.Locale;

/**
 * 中国大陆坐标系（GCJ-02 / 火星坐标系）与 WGS-84 互转工具。
 *
 * 用于在高德、腾讯等国内在线瓦片底图上对原生 GPS（WGS-84）做零偏移纠偏；
 * 使用 Mapsforge 离线地图或境外 OSM/Esri 瓦片时不触发纠偏。
 * 纯 Java 8，零第三方依赖，支持传入复用数组避免 30fps 绘制时的堆分配。
 */
final class GeoCN {
    private GeoCN() { }

    private static final double A = 6378245.0;
    private static final double EE = 0.00669342162296594323;

    /** 是否大致位于中国大陆纠偏范围内（粗略矩形边界，境外直接透传不偏）。 */
    static boolean inChina(double lat, double lon) {
        return lon >= 72.004 && lon <= 137.8347 && lat >= 0.8293 && lat <= 55.8271;
    }

    /** 粗略判断自定义瓦片 URL 是否为国内 GCJ-02 图源（高德 / 腾讯）。 */
    static boolean isGcjUrl(String url) {
        if (url == null || url.length() == 0) return false;
        String u = url.toLowerCase(Locale.US);
        return u.contains("autonavi.com") || u.contains("amap.com") || u.contains("amap.cn")
                || u.contains("gtimg.com") || u.contains("map.qq.com");
    }

    /** WGS-84 → GCJ-02，结果写入 out[0]=lat, out[1]=lon（零分配）。 */
    static void wgsToGcj(double lat, double lon, double[] out) {
        if (!inChina(lat, lon)) {
            out[0] = lat;
            out[1] = lon;
            return;
        }
        double dLat = transformLat(lon - 105.0, lat - 35.0);
        double dLon = transformLon(lon - 105.0, lat - 35.0);
        double radLat = lat / 180.0 * Math.PI;
        double magic = Math.sin(radLat);
        magic = 1.0 - EE * magic * magic;
        double sqrtMagic = Math.sqrt(magic);
        dLat = (dLat * 180.0) / ((A * (1.0 - EE)) / (magic * sqrtMagic) * Math.PI);
        dLon = (dLon * 180.0) / (A / sqrtMagic * Math.cos(radLat) * Math.PI);
        out[0] = lat + dLat;
        out[1] = lon + dLon;
    }

    /** WGS-84 → GCJ-02，返回新数组 {lat, lon}。 */
    static double[] wgsToGcj(double lat, double lon) {
        double[] out = new double[2];
        wgsToGcj(lat, lon, out);
        return out;
    }

    /** GCJ-02 → WGS-84（两次牛顿迭代，精度优于 0.01 米）。 */
    static double[] gcjToWgs(double lat, double lon) {
        if (!inChina(lat, lon)) return new double[]{lat, lon};
        double wLat = lat, wLon = lon;
        double[] tmp = new double[2];
        for (int i = 0; i < 3; i++) {
            wgsToGcj(wLat, wLon, tmp);
            wLat += lat - tmp[0];
            wLon += lon - tmp[1];
        }
        return new double[]{wLat, wLon};
    }

    private static double transformLat(double x, double y) {
        double ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x));
        ret += (20.0 * Math.sin(6.0 * x * Math.PI) + 20.0 * Math.sin(2.0 * x * Math.PI)) * 2.0 / 3.0;
        ret += (20.0 * Math.sin(y * Math.PI) + 40.0 * Math.sin(y / 3.0 * Math.PI)) * 2.0 / 3.0;
        ret += (160.0 * Math.sin(y / 12.0 * Math.PI) + 320.0 * Math.sin(y * Math.PI / 30.0)) * 2.0 / 3.0;
        return ret;
    }

    private static double transformLon(double x, double y) {
        double ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x));
        ret += (20.0 * Math.sin(6.0 * x * Math.PI) + 20.0 * Math.sin(2.0 * x * Math.PI)) * 2.0 / 3.0;
        ret += (20.0 * Math.sin(x * Math.PI) + 40.0 * Math.sin(x / 3.0 * Math.PI)) * 2.0 / 3.0;
        ret += (150.0 * Math.sin(x / 12.0 * Math.PI) + 300.0 * Math.sin(x / 30.0 * Math.PI)) * 2.0 / 3.0;
        return ret;
    }
}
