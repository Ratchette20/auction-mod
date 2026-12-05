package net.ahmod.auctionhouse.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class AuctionHouseConfig {
    public static final ForgeConfigSpec CLIENT_SPEC;

    public static final ForgeConfigSpec.ConfigValue<String> backgroundColor;
    public static final ForgeConfigSpec.ConfigValue<String> panelColor;
    public static final ForgeConfigSpec.ConfigValue<String> panelLightColor;
    public static final ForgeConfigSpec.ConfigValue<String> borderColor;
    public static final ForgeConfigSpec.ConfigValue<String> itemBorderColor;
    public static final ForgeConfigSpec.ConfigValue<String> itemBorderSelectedColor;
    public static final ForgeConfigSpec.ConfigValue<String> offerBorderColor;
    public static final ForgeConfigSpec.ConfigValue<String> offerBorderReadyColor;
    public static final ForgeConfigSpec.ConfigValue<String> accentColor;
    public static final ForgeConfigSpec.ConfigValue<String> accentBrightColor;
    public static final ForgeConfigSpec.ConfigValue<String> positiveColor;
    public static final ForgeConfigSpec.ConfigValue<String> textColor;
    public static final ForgeConfigSpec.ConfigValue<String> textDimColor;
    public static final ForgeConfigSpec.ConfigValue<String> textMutedColor;
    public static final ForgeConfigSpec.ConfigValue<String> fallbackHeadTexture;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("colors");
        builder.comment("All colors are hex: \"#RRGGBB\" or \"#AARRGGBB\" with alpha.");
        backgroundColor = builder.define("backgroundColor", "#FF141414");
        panelColor = builder.define("panelColor", "#FF1c1c1c");
        panelLightColor = builder.define("panelLightColor", "#FF232323");
        borderColor = builder.define("borderColor", "#FF2c2c2c");
        itemBorderColor = builder.comment("Outline around item icons/slots (auction listings, shop grid, trade offers).")
                .define("itemBorderColor", "#FF2c2c2c");
        itemBorderSelectedColor = builder.comment("Outline for a currently-selected item slot.")
                .define("itemBorderSelectedColor", "#FFe0342f");
        offerBorderColor = builder.comment("Outline around each side's trade offer box (/trade).")
                .define("offerBorderColor", "#FF2c2c2c");
        offerBorderReadyColor = builder.comment("Outline once that side has clicked Ready.")
                .define("offerBorderReadyColor", "#FF52c76b");
        accentColor = builder.define("accentColor", "#FFb02324");
        accentBrightColor = builder.define("accentBrightColor", "#FFe0342f");
        positiveColor = builder.define("positiveColor", "#FF52c76b");
        textColor = builder.define("textColor", "#FFe6e6e6");
        textDimColor = builder.define("textDimColor", "#FF9a9a9a");
        textMutedColor = builder.define("textMutedColor", "#FF6e6e6e");
        builder.pop();

        builder.push("textures");
        fallbackHeadTexture = builder.define("fallbackHeadTexture", "textures/entity/player/wide/steve.png");
        builder.pop();

        CLIENT_SPEC = builder.build();
    }

    private AuctionHouseConfig() {}
}
