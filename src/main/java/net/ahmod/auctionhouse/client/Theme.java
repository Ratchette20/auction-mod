package net.ahmod.auctionhouse.client;

import net.ahmod.auctionhouse.config.AuctionHouseConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public class Theme {
    private Theme() {}

    public static int background() { return parse(pick("background", AuctionHouseConfig.backgroundColor.get()), 0xFF141414); }
    public static int panel() { return parse(pick("panel", AuctionHouseConfig.panelColor.get()), 0xFF1c1c1c); }
    public static int panelLight() { return parse(pick("panelLight", AuctionHouseConfig.panelLightColor.get()), 0xFF232323); }
    public static int border() { return parse(pick("border", AuctionHouseConfig.borderColor.get()), 0xFF2c2c2c); }
    public static int itemBorder() { return parse(pick("itemBorder", AuctionHouseConfig.itemBorderColor.get()), 0xFF2c2c2c); }
    public static int itemBorderSelected() { return parse(pick("itemBorderSelected", AuctionHouseConfig.itemBorderSelectedColor.get()), 0xFFe0342f); }
    public static int offerBorder() { return parse(pick("offerBorder", AuctionHouseConfig.offerBorderColor.get()), 0xFF2c2c2c); }
    public static int offerBorderReady() { return parse(pick("offerBorderReady", AuctionHouseConfig.offerBorderReadyColor.get()), 0xFF52c76b); }
    public static int accent() { return parse(pick("accent", AuctionHouseConfig.accentColor.get()), 0xFFb02324); }
    public static int accentBright() { return parse(pick("accentBright", AuctionHouseConfig.accentBrightColor.get()), 0xFFe0342f); }
    public static int positive() { return parse(pick("positive", AuctionHouseConfig.positiveColor.get()), 0xFF52c76b); }
    public static int text() { return parse(pick("text", AuctionHouseConfig.textColor.get()), 0xFFe6e6e6); }
    public static int textDim() { return parse(pick("textDim", AuctionHouseConfig.textDimColor.get()), 0xFF9a9a9a); }
    public static int textMuted() { return parse(pick("textMuted", AuctionHouseConfig.textMutedColor.get()), 0xFF6e6e6e); }

    /** Color by key name (used to export a template pack). */
    public static int byKey(String key) {
        return switch (key) {
            case "background" -> background();
            case "panel" -> panel();
            case "panelLight" -> panelLight();
            case "border" -> border();
            case "itemBorder" -> itemBorder();
            case "itemBorderSelected" -> itemBorderSelected();
            case "offerBorder" -> offerBorder();
            case "offerBorderReady" -> offerBorderReady();
            case "accent" -> accent();
            case "accentBright" -> accentBright();
            case "positive" -> positive();
            case "text" -> text();
            case "textDim" -> textDim();
            default -> textMuted();
        };
    }

    /** Theme pack value if present, otherwise the value from the toml config. */
    private static String pick(String key, String tomlValue) {
        String v = ThemeManager.color(key);
        return v != null ? v : tomlValue;
    }

    /**
     * Draws a window background: the pack's background.png if there is one, else a flat color.
     * Use this for the main panel of EVERY screen so imported styles apply everywhere.
     */
    public static void drawPanelBackground(GuiGraphics g, int x, int y, int w, int h, int fallbackColor) {
        ResourceLocation tex = ThemeManager.backgroundTexture();
        if (tex == null) {
            g.fill(x, y, x + w, y + h, fallbackColor);
            return;
        }
        int tw = ThemeManager.backgroundWidth(), th = ThemeManager.backgroundHeight();
        g.blit(tex, x, y, w, h, 0f, 0f, tw, th, tw, th);
    }

    public static ResourceLocation fallbackHead() {
        ResourceLocation packHead = ThemeManager.headTexture();
        if (packHead != null) return packHead;
        try {
            String path = AuctionHouseConfig.fallbackHeadTexture.get();
            if (path == null || path.isBlank()) throw new IllegalArgumentException();
            return new ResourceLocation(path);
        } catch (Exception e) {
            return new ResourceLocation("textures/entity/player/wide/steve.png");
        }
    }

    private static int parse(String hex, int fallback) {
        if (hex == null) return fallback;
        String s = hex.trim();
        if (s.startsWith("#")) s = s.substring(1);
        try {
            if (s.length() == 6) return 0xFF000000 | Integer.parseInt(s, 16);
            if (s.length() == 8) return (int) Long.parseLong(s, 16);
        } catch (NumberFormatException ignored) {}
        return fallback;
    }
}
