package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncShopPacket;
import net.ahmod.auctionhouse.shop.ShopEntry;
import net.ahmod.auctionhouse.shop.ShopSavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;

/**
 * /shop admin add <item> <buyPrice> <sellPrice>  -> -1 for either price disables that direction
 * /shop admin remove <item>
 * Both op level 2, same style as "/ah admin".
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ShopAdminCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(src -> src.hasPermission(2));

        RequiredArgumentBuilder<CommandSourceStack, ?> addItem =
                Commands.argument("item", ItemArgument.item(event.getBuildContext()));
        RequiredArgumentBuilder<CommandSourceStack, Double> addBuy =
                Commands.argument("buyPrice", DoubleArgumentType.doubleArg(-1));
        RequiredArgumentBuilder<CommandSourceStack, Double> addSell =
                Commands.argument("sellPrice", DoubleArgumentType.doubleArg(-1));

        addSell.executes(ctx -> {
            ItemInput itemInput = ItemArgument.getItem(ctx, "item");
            double buyPrice = DoubleArgumentType.getDouble(ctx, "buyPrice");
            double sellPrice = DoubleArgumentType.getDouble(ctx, "sellPrice");
            ItemStack template = itemInput.createItemStack(1, false);

            ServerLevel level = ctx.getSource().getLevel();
            ShopSavedData data = ShopSavedData.get(level);
            data.put(new ShopEntry(template, buyPrice, sellPrice));
            broadcast(level, data);

            ctx.getSource().sendSuccess(() -> Component.literal("Boutique : " + template.getHoverName().getString()
                    + " -> achat " + (buyPrice < 0 ? "désactivé" : buyPrice + " $")
                    + ", vente " + (sellPrice < 0 ? "désactivée" : sellPrice + " $")), true);
            return 1;
        });
        addBuy.then(addSell);
        addItem.then(addBuy);
        admin.then(Commands.literal("add").then(addItem));

        RequiredArgumentBuilder<CommandSourceStack, ?> removeItem =
                Commands.argument("item", ItemArgument.item(event.getBuildContext()));
        removeItem.executes(ctx -> {
            ItemInput itemInput = ItemArgument.getItem(ctx, "item");
            ItemStack template = itemInput.createItemStack(1, false);
            ServerLevel level = ctx.getSource().getLevel();
            ShopSavedData data = ShopSavedData.get(level);
            boolean removed = data.remove(ShopSavedData.keyOf(template));
            if (!removed) {
                ctx.getSource().sendFailure(Component.literal(
                        template.getHoverName().getString() + " n'est pas dans la boutique."));
                return 0;
            }
            broadcast(level, data);
            ctx.getSource().sendSuccess(() -> Component.literal(
                    template.getHoverName().getString() + " retiré de la boutique."), true);
            return 1;
        });
        admin.then(Commands.literal("remove").then(removeItem));

        event.getDispatcher().register(Commands.literal("shop").then(admin));
    }

    private static void broadcast(ServerLevel level, ShopSavedData data) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            NetworkHandler.sendToPlayer(new SyncShopPacket(new ArrayList<>(data.getEntries())), p);
        }
    }
}
