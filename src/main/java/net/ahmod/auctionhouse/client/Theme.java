package net.ahmod.auctionhouse.client;

import net.ahmod.auctionhouse.config.AuctionHouseConfig;
import net.minecraft.resources.ResourceLocation;

public class Theme {
    private Theme() {}

    public static int background() { return parse(AuctionHouseConfig.backgroundColor.get(), 0xFF141414); }
    public static int panel() { return parse(AuctionHouseConfig.panelColor.get(), 0xFF1c1c1c); }
    public static int panelLight() { return parse(AuctionHouseConfig.panelLightColor.get(), 0xFF232323); }
    public static int border() { return parse(AuctionHouseConfig.borderColor.get(), 0xFF2c2c2c); }
    public static int itemBorder() { return parse(AuctionHouseConfig.itemBorderColor.get(), 0xFF2c2c2c); }
    public static int itemBorderSelected() { return parse(AuctionHouseConfig.itemBorderSelectedColor.get(), 0xFFe0342f); }
    public static int offerBorder() { return parse(AuctionHouseConfig.offerBorderColor.get(), 0xFF2c2c2c); }
    public static int offerBorderReady() { return parse(AuctionHouseConfig.offerBorderReadyColor.get(), 0xFF52c76b); }
    public static int accent() { return parse(AuctionHouseConfig.accentColor.get(), 0xFFb02324); }
    public static int accentBright() { return parse(AuctionHouseConfig.accentBrightColor.get(), 0xFFe0342f); }
    public static int positive() { return parse(AuctionHouseConfig.positiveColor.get(), 0xFF52c76b); }
    public static int text() { return parse(AuctionHouseConfig.textColor.get(), 0xFFe6e6e6); }
    public static int textDim() { return parse(AuctionHouseConfig.textDimColor.get(), 0xFF9a9a9a); }
    public static int textMuted() { return parse(AuctionHouseConfig.textMutedColor.get(), 0xFF6e6e6e); }

    public static ResourceLocation fallbackHead() {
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
