package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.client.ThemeManager;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Client-side /ahtheme: import and switch interface styles for every screen of the mod.
 *   /ahtheme list | use <nom> | reload | reset | export <nom> | folder
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ThemeCommand {

    @SubscribeEvent
    public static void onRegister(RegisterClientCommandsEvent event) {
        var root = literal("ahtheme");

        root.then(literal("list").executes(c -> {
            List<String> names = ThemeManager.list();
            String active = ThemeManager.activeName();
            msg(c.getSource(), "Styles disponibles (" + names.size() + ") - actif : " + (active.isEmpty() ? "défaut" : active), ChatFormatting.GOLD);
            for (String n : names) msg(c.getSource(), " - " + n + (n.equals(active) ? "  (actif)" : ""), ChatFormatting.WHITE);
            return names.size();
        }));

        root.then(literal("use").then(argument("name", StringArgumentType.word())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(ThemeManager.list(), b))
                .executes(c -> {
                    String err = ThemeManager.use(StringArgumentType.getString(c, "name"));
                    if (err != null) { c.getSource().sendFailure(Component.literal(err)); return 0; }
                    msg(c.getSource(), "Style appliqué. Rouvrez l'interface pour le voir.", ChatFormatting.GREEN);
                    return 1;
                })));

        root.then(literal("reload").executes(c -> {
            ThemeManager.reload();
            msg(c.getSource(), "Style rechargé.", ChatFormatting.GREEN);
            return 1;
        }));

        root.then(literal("reset").executes(c -> {
            ThemeManager.reset();
            msg(c.getSource(), "Style par défaut rétabli.", ChatFormatting.GREEN);
            return 1;
        }));

        root.then(literal("export").then(argument("name", StringArgumentType.word()).executes(c -> {
            String name = StringArgumentType.getString(c, "name");
            String err = ThemeManager.export(name);
            if (err != null) { c.getSource().sendFailure(Component.literal(err)); return 0; }
            msg(c.getSource(), "Modèle créé dans config/auctionhouse/themes/" + name + " - modifiez theme.json puis /ahtheme use " + name, ChatFormatting.GREEN);
            return 1;
        })));

        root.then(literal("folder").executes(c -> {
            Util.getPlatform().openFile(ThemeManager.themesDir().toFile());
            return 1;
        }));

        event.getDispatcher().register(root);
    }

    private static void msg(CommandSourceStack src, String text, ChatFormatting color) {
        src.sendSuccess(() -> Component.literal(text).withStyle(color), false);
    }
}
