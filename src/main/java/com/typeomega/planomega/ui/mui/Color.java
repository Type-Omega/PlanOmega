package com.typeomega.planomega.ui.mui;

/**
 * ARGB color manipulation helpers mirroring ModularUI2's {@code Color} utility for ported code.
 */
public final class Color {

    private Color() {}

    public static int rgb(final int r, final int g, final int b) {
        return argb(r, g, b, 255);
    }

    public static int argb(final int r, final int g, final int b, final int a) {
        return ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public static int argb(final int color, final int alpha) {
        return withAlpha(color, alpha);
    }

    public static int withAlpha(final int color, final int alpha) {
        return (color & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static int withAlpha(final int color, final float alpha) {
        return withAlpha(color, Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f));
    }

    public static int getAlpha(final int color) {
        return (color >>> 24) & 0xFF;
    }

    public static int getRed(final int color) {
        return (color >>> 16) & 0xFF;
    }

    public static int getGreen(final int color) {
        return (color >>> 8) & 0xFF;
    }

    public static int getBlue(final int color) {
        return color & 0xFF;
    }

    public static float getAlphaF(final int color) {
        return getAlpha(color) / 255f;
    }

    public static float getRedF(final int color) {
        return getRed(color) / 255f;
    }

    public static float getGreenF(final int color) {
        return getGreen(color) / 255f;
    }

    public static float getBlueF(final int color) {
        return getBlue(color) / 255f;
    }

    public static float getLuminance(final int color) {
        return (0.299f * getRedF(color)) + (0.587f * getGreenF(color)) + (0.114f * getBlueF(color));
    }

    public static int interpolate(final int a, final int b, final float t) {
        final float u = Math.max(0f, Math.min(1f, t));
        final int da = Math.round(getAlpha(a) + (getAlpha(b) - getAlpha(a)) * u);
        final int dr = Math.round(getRed(a) + (getRed(b) - getRed(a)) * u);
        final int dg = Math.round(getGreen(a) + (getGreen(b) - getGreen(a)) * u);
        final int db = Math.round(getBlue(a) + (getBlue(b) - getBlue(a)) * u);
        return argb(dr, dg, db, da);
    }

    public static int darker(final int color, final double factor) {
        final int r = Math.max(0, (int) Math.round(getRed(color) * factor));
        final int g = Math.max(0, (int) Math.round(getGreen(color) * factor));
        final int b = Math.max(0, (int) Math.round(getBlue(color) * factor));
        return argb(r, g, b, getAlpha(color));
    }

    public static int brighter(final int color, final double factor) {
        final int r = Math.min(255, (int) Math.round(getRed(color) * factor));
        final int g = Math.min(255, (int) Math.round(getGreen(color) * factor));
        final int b = Math.min(255, (int) Math.round(getBlue(color) * factor));
        return argb(r, g, b, getAlpha(color));
    }
}
