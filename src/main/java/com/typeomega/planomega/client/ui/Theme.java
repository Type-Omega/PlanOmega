package com.typeomega.planomega.client.ui;

import com.typeomega.planomega.PlanOmega;
import com.typeomega.planomega.model.VoltageTier;
import net.minecraft.resources.ResourceLocation;

/**
 * Visual theme tokens for Plan Omega's GTNH-Planner-inspired dark industrial canvas UI.
 * Color ramp and GT voltage tier palette adapted from GTNH Planner (MIT).
 *
 * // EN: GTNH-Planner-aligned dark charcoal palette, bevel tokens, and GT voltage tier colors.
 * // PT: Paleta cinza-carvão alinhada ao GTNH Planner, tokens de relevo e cores de tensão GT.
 * // ZH: 与 GTNH Planner 对齐的深炭灰配色、立体倒角颜色和 GT 电压等级色板。
 */
public final class Theme {

    public static final ResourceLocation ICON_64 = ResourceLocation.fromNamespaceAndPath(
            PlanOmega.MOD_ID, "textures/logo/plan_omega_icon_64.png"
    );
    public static final ResourceLocation LOGO_1X = ResourceLocation.fromNamespaceAndPath(
            PlanOmega.MOD_ID, "textures/logo/plan_omega_logo_1x.png"
    );

    // Lucide-style toolbar & badge icons (32x32 RGBA)
    public static final ResourceLocation ICON_RECIPE = icon("recipe");
    public static final ResourceLocation ICON_NOTE = icon("note");
    public static final ResourceLocation ICON_SANDBOX = icon("sandbox");
    public static final ResourceLocation ICON_GROUP = icon("group");
    public static final ResourceLocation ICON_UNDO = icon("undo");
    public static final ResourceLocation ICON_REDO = icon("redo");
    public static final ResourceLocation ICON_GRID = icon("grid");
    public static final ResourceLocation ICON_SNAP = icon("snap");
    public static final ResourceLocation ICON_FIT = icon("fit");
    public static final ResourceLocation ICON_LAYOUT = icon("layout");
    public static final ResourceLocation ICON_EXPORT = icon("export");
    public static final ResourceLocation ICON_SUMMARY = icon("summary");
    public static final ResourceLocation ICON_PLANS = icon("plans");
    public static final ResourceLocation ICON_WARNING = icon("warning");

    private static ResourceLocation icon(String name) {
        return ResourceLocation.fromNamespaceAndPath(PlanOmega.MOD_ID, "textures/icons/" + name + ".png");
    }

    // EN: Dark charcoal canvas with sparse dot grid (GTNH Planner style).
    // PT: Canvas cinza-carvão escuro com grade esparsa de pontos (estilo GTNH Planner).
    // ZH: 带稀疏点阵网格的深炭灰画布（GTNH Planner 风格）。
    public static final int CANVAS_BG = 0xFF25272B;
    public static final int CANVAS_DOT = 0xFF3E424A;
    public static final int CANVAS_ORIGIN_DOT = 0xFF5EE9B5;
    public static final int GRID_MINOR = 0xFF2E3137;
    public static final int GRID_MAJOR = 0xFF3A3E46;
    public static final int GRID_ORIGIN = 0xFF5EE9B5;

    // Chrome (top bar / overview rail / toolbar / modals)
    public static final int BAR_BG = 0xF214161A;
    public static final int BAR_BORDER = 0xFF2C2E34;
    public static final int BTN_BG = 0xFF26282D;
    public static final int BTN_HOVER = 0xFF31343A;
    public static final int BTN_ACTIVE = 0xFF3B4252;
    public static final int BTN_BORDER = 0xFF17191D;

    // Text & semantic accents
    public static final int TEXT_PRIMARY = 0xFFE8E9EE;
    public static final int TEXT_SECONDARY = 0xFF9A9CA4;
    public static final int TEXT_MUTED = 0xFF6F737C;
    public static final int ACCENT_TEAL = 0xFF22D3EE;
    public static final int SELECTION = ACCENT_TEAL;
    public static final int ACCENT_AMBER = 0xFFFCD34D;
    public static final int GOLD = 0xFFFFD257;
    public static final int SOURCE_INK = 0xFF78B6F4;
    public static final int PRODUCT_INK = 0xFFF59A5C;
    public static final int OK_INK = 0xFF5EE9B5;
    public static final int RED_INK = 0xFFE05252;

    // Card surfaces & bevels (GTNH Planner CardPaint / Hyb ramp)
    public static final int CARD_SURFACE = 0xFF23252A;
    public static final int CARD_EDGE = 0xFF34363C;
    public static final int CARD_HAIR = 0xFF2C2E34;
    public static final int CARD_WELL_BG = 0xFF1A1C20;
    public static final int CARD_WELL_EDGE = 0xFF0E0F12;
    public static final int CARD_WELL_HI = 0xFF2F3138;
    public static final int CARD_WELL_LO = 0xFF141518;

    public static final int TILE_BG = 0xFF2B2D33;
    public static final int TILE_HOVER = 0xFF31343A;
    public static final int TILE_EDGE = 0xFF121418;
    public static final int TILE_HI = 0xFF3B3E45;
    public static final int TILE_LO = 0xFF222428;

    public static final int KEY_BG = 0xFF26282D;
    public static final int KEY_HOVER = 0xFF2D2F35;
    public static final int KEY_EDGE = 0xFF111317;
    public static final int KEY_HI = 0xFF4A4C54;
    public static final int KEY_LO = 0xFF17191D;
    public static final int NAMEBAR_BG = 0xFF2D2F35;

    // Unwired / free port tile stripes
    public static final int IN_BODY = 0xFF292F38;
    public static final int IN_STRIPE = 0xFF2E3844;
    public static final int IN_EDGE = 0xFF4F6986;
    public static final int OUT_BODY = 0xFF322D2E;
    public static final int OUT_STRIPE = 0xFF3E3431;
    public static final int OUT_EDGE = 0xFF815E49;

    // Legacy node aliases kept for non-process nodes (groups, sticky notes)
    public static final int NODE_BG = 0xEE23252A;
    public static final int NODE_HEADER_BG = 0xFF2D2F35;
    public static final int NODE_VIRTUAL_HEADER_BG = 0xFF322B1C;
    public static final int NODE_BORDER = 0xFF34363C;
    public static final int NODE_SELECTED_BORDER = 0xFF22D3EE;
    public static final int NODE_VIRTUAL_BORDER = 0xFFFFD257;

    // Selection marquee & modals
    public static final int MARQUEE_FILL = 0x3322D3EE;
    public static final int MARQUEE_BORDER = 0xCC22D3EE;
    public static final int MODAL_BACKDROP = 0xAA0A0C0F;
    public static final int MODAL_BG = 0xF51E2025;

    // GT Voltage Tier palette: {bg, border, text, underline(0/1)}
    private static final int[][] GT_TIER_COLORS = {
            {0xFFFF5555, 0xFF8C2F2F, 0xFFFFFFFF, 0}, // ULV
            {0xFF00AA00, 0xFF005E00, 0xFFFFFFFF, 0}, // LV
            {0xFFFFAA00, 0xFF8C5E00, 0xFF111111, 0}, // MV
            {0xFFFFFF55, 0xFF8C8C2F, 0xFF111111, 0}, // HV
            {0xFF555555, 0xFF2F2F2F, 0xFFFFFFFF, 0}, // EV
            {0xFF5555FF, 0xFF2F2F8C, 0xFFFFFFFF, 0}, // IV
            {0xFFFF55FF, 0xFF8C2F8C, 0xFFFFFFFF, 0}, // LuV
            {0xFF55FFFF, 0xFF2F8C8C, 0xFF111111, 0}, // ZPM
            {0xFF00AA00, 0xFF005E00, 0xFFFFFFFF, 1}, // UV
            {0xFFAA0000, 0xFF5E0000, 0xFFFFFFFF, 1}, // UHV
            {0xFFAA00AA, 0xFF5E005E, 0xFFFFFFFF, 1}, // UEV
            {0xFF0000AA, 0xFF00005E, 0xFFFFFFFF, 1}, // UIV
            {0xFFFF5555, 0xFF8C2F2F, 0xFFFFFFFF, 1}, // UMV
            {0xFFAA0000, 0xFF5E0000, 0xFFFFFFFF, 1}, // OpV
            {0xFFFFFFFF, 0xFF8C8C8C, 0xFF111111, 1}  // MAX
    };

    private Theme() {
    }

    public static int withAlpha(int argb, int alpha) {
        return (alpha << 24) | (argb & 0x00FFFFFF);
    }

    public static int mix(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int oa = Math.round(ba + (aa - ba) * k);
        int or = Math.round(br + (ar - br) * k);
        int og = Math.round(bg + (ag - bg) * k);
        int ob = Math.round(bb + (ab - bb) * k);
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    public static int gtTierBg(int tierIndex) {
        int idx = Math.max(0, Math.min(GT_TIER_COLORS.length - 1, tierIndex));
        return GT_TIER_COLORS[idx][0];
    }

    public static int gtTierBorder(int tierIndex) {
        int idx = Math.max(0, Math.min(GT_TIER_COLORS.length - 1, tierIndex));
        return GT_TIER_COLORS[idx][1];
    }

    public static int gtTierText(int tierIndex) {
        int idx = Math.max(0, Math.min(GT_TIER_COLORS.length - 1, tierIndex));
        return GT_TIER_COLORS[idx][2];
    }

    public static boolean gtTierUnderline(int tierIndex) {
        int idx = Math.max(0, Math.min(GT_TIER_COLORS.length - 1, tierIndex));
        return GT_TIER_COLORS[idx][3] != 0;
    }

    public static String gtTierName(int tierIndex) {
        return VoltageTier.byIndex(tierIndex).shortName();
    }
}
