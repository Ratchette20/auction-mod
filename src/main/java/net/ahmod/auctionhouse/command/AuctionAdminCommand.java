package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.auction.AuctionHouseSavedData;
import net.ahmod.auctionhouse.auction.AuctionListing;
import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.OpenAdminManagePacket;
import net.ahmod.auctionhouse.network.packets.SyncBalancePacket;
import net.ahmod.auctionhouse.network.packets.SyncLimitPacket;
import net.ahmod.auctionhouse.network.packets.SyncListingsPacket;
import net.ahmod.auctionhouse.network.packets.SyncProfessionPacket;
import net.ahmod.auctionhouse.profession.ProfessionCapability;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Every permission-gated command lives under "/ah admin ..." (op level 2):
 *
 *   /ah admin add <item> <quantity> <price>   -> quantity 0 = infinite stock. Never expires.
 *   /ah admin remove                           -> opens the "Gestion des enchères" GUI, listing
 *                                                 EVERY active listing (any seller) with a delete
 *                                                 button per row.
 *   /ah admin remove <item>                    -> command-line shortcut: removes the Admin
 *                                                 listing(s) for that item directly.
 *   /ah admin limit+ <player> <amount>         -> raises that player's max active listings
 *   /ah admin limit- <player> <amount>         -> lowers it (floor 0)
 *   /ah admin setlimit <player> <amount>       -> sets it exactly (-1 = no limit)
 *   /ah admin ecoadd <player> <amount>         -> credits the player
 *   /ah admin ecoremove <player> <amount>      -> debits the player (clamped at 0)
 *   /ah admin ecoset <player> <amount>         -> sets the balance to an exact value
 *   /ah admin ecobalance <player>              -> prints the player's current balance
 *   /ah admin setprofession <player> <name>    -> foundation for a future professions system
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class AuctionAdminCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(src -> src.hasPermission(2));

        // ---- /ah admin add <item> <quantity> <price> ----
        RequiredArgumentBuilder<CommandSourceStack, ?> addItem =
                Commands.argument("item", ItemArgument.item(event.getBuildContext()));
        RequiredArgumentBuilder<CommandSourceStack, Integer> addQuantity =
                Commands.argument("quantity", IntegerArgumentType.integer(0));
        RequiredArgumentBuilder<CommandSourceStack, Double> addPrice =
                Commands.argument("price", DoubleArgumentType.doubleArg(0.01));

        addPrice.executes(ctx -> {
            ItemInput itemInput = ItemArgument.getItem(ctx, "item");
            int quantity = IntegerArgumentType.getInteger(ctx, "quantity");
            double price = DoubleArgumentType.getDouble(ctx, "price");
            boolean infinite = quantity <= 0;

            ItemStack template = itemInput.createItemStack(1, false);
            ServerLevel level = ctx.getSource().getLevel();

            AuctionListing listing = new AuctionListing(UUID.randomUUID(), AuctionListing.ADMIN_UUID,
                    "Admin", template, infinite ? 0 : quantity, price, 0L, infinite, true);

            AuctionHouseSavedData data = AuctionHouseSavedData.get(level);
            data.addListing(listing);
            broadcastListings(level, data);

            ctx.getSource().sendSuccess(() -> Component.literal("Enchère Admin créée : "
                    + (infinite ? "stock infini" : quantity + "x") + " "
                    + template.getHoverName().getString() + " à " + price + " $"), true);
            return 1;
        });
        addQuantity.then(addPrice);
        addItem.then(addQuantity);

        LiteralArgumentBuilder<CommandSourceStack> removeLiteral = Commands.literal("remove");

        removeLiteral.executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            AuctionHouseSavedData data = AuctionHouseSavedData.get(ctx.getSource().getLevel());
            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), player);
            NetworkHandler.sendToPlayer(new OpenAdminManagePacket(), player);
            return 1;
        });

        RequiredArgumentBuilder<CommandSourceStack, ?> removeItem =
                Commands.argument("item", ItemArgument.item(event.getBuildContext()));
        removeItem.executes(ctx -> {
            ItemInput itemInput = ItemArgument.getItem(ctx, "item");
            ItemStack template = itemInput.createItemStack(1, false);
            ServerLevel level = ctx.getSource().getLevel();
            AuctionHouseSavedData data = AuctionHouseSavedData.get(level);

            List<AuctionListing> toRemove = data.getListings().stream()
                    .filter(AuctionListing::isAdmin)
                    .filter(l -> ItemStack.isSameItemSameTags(l.item, template))
                    .toList();

            if (toRemove.isEmpty()) {
                ctx.getSource().sendFailure(Component.literal(
                        "Aucune enchère Admin trouvée pour " + template.getHoverName().getString() + "."));
                return 0;
            }

            for (AuctionListing listing : toRemove) data.removeListing(listing.id);
            broadcastListings(level, data);

            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Enchère(s) Admin supprimée(s) pour " + template.getHoverName().getString() + "."), true);
            return 1;
        });
        removeLiteral.then(removeItem);

        admin.then(Commands.literal("add").then(addItem));
        admin.then(removeLiteral);

        // ---- /ah admin limit+ <player> <amount> ----
        admin.then(Commands.literal("limit+")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                    AuctionHouseSavedData data = AuctionHouseSavedData.get(ctx.getSource().getLevel());
                                    int newLimit = data.adjustSellLimit(target.getUUID(), amount);
                                    NetworkHandler.sendToPlayer(new SyncLimitPacket(newLimit), target);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Limite de " + target.getGameProfile().getName() + " : " + newLimit + " enchère(s) max."), true);
                                    return 1;
                                }))));

        // ---- /ah admin limit- <player> <amount> ----
        admin.then(Commands.literal("limit-")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                    AuctionHouseSavedData data = AuctionHouseSavedData.get(ctx.getSource().getLevel());
                                    int newLimit = data.adjustSellLimit(target.getUUID(), -amount);
                                    NetworkHandler.sendToPlayer(new SyncLimitPacket(newLimit), target);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Limite de " + target.getGameProfile().getName() + " : " + newLimit + " enchère(s) max."), true);
                                    return 1;
                                }))));

        // ---- /ah admin setlimit <player> <amount> (-1 = pas de limite) ----
        admin.then(Commands.literal("setlimit")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", IntegerArgumentType.integer(-1))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    int amount = IntegerArgumentType.getInteger(ctx, "amount");
                                    AuctionHouseSavedData data = AuctionHouseSavedData.get(ctx.getSource().getLevel());
                                    data.setSellLimit(target.getUUID(), amount);
                                    NetworkHandler.sendToPlayer(new SyncLimitPacket(amount), target);
                                    String msg = amount < 0
                                            ? "Limite de " + target.getGameProfile().getName() + " supprimée (illimité)."
                                            : "Limite de " + target.getGameProfile().getName() + " fixée à " + amount + ".";
                                    ctx.getSource().sendSuccess(() -> Component.literal(msg), true);
                                    return 1;
                                }))));

        // ---- /ah admin ecoadd <player> <amount> ----
        admin.then(Commands.literal("ecoadd")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    double amount = DoubleArgumentType.getDouble(ctx, "amount");
                                    target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                                        eco.add(amount);
                                        NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), target);
                                    });
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                            "Ajouté %.2f $ à %s.", amount, target.getGameProfile().getName())), true);
                                    return 1;
                                }))));

        // ---- /ah admin ecoremove <player> <amount> ----
        admin.then(Commands.literal("ecoremove")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    double amount = DoubleArgumentType.getDouble(ctx, "amount");
                                    target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                                        eco.setBalance(eco.getBalance() - amount);
                                        NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), target);
                                    });
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                            "Retiré %.2f $ à %s.", amount, target.getGameProfile().getName())), true);
                                    return 1;
                                }))));

        // ---- /ah admin ecoset <player> <amount> ----
        admin.then(Commands.literal("ecoset")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    double amount = DoubleArgumentType.getDouble(ctx, "amount");
                                    target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                                        eco.setBalance(amount);
                                        NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), target);
                                    });
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                            "Solde de %s défini à %.2f $.", target.getGameProfile().getName(), amount)), true);
                                    return 1;
                                }))));

        // ---- /ah admin ecobalance <player> ----
        admin.then(Commands.literal("ecobalance")
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                            double[] balance = {0};
                            target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> balance[0] = eco.getBalance());
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "%s possède %.2f $.", target.getGameProfile().getName(), balance[0])), false);
                            return 1;
                        })));

        // ---- /ah admin setprofession <player> <name> (foundation for a future professions system) ----
        admin.then(Commands.literal("setprofession")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    String name = StringArgumentType.getString(ctx, "name");
                                    target.getCapability(ProfessionCapability.PROFESSION).ifPresent(prof -> {
                                        prof.setProfession(name);
                                        NetworkHandler.sendToPlayer(new SyncProfessionPacket(prof.getProfession()), target);
                                    });
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Métier de " + target.getGameProfile().getName() + " défini à : " + name), true);
                                    return 1;
                                }))));

        event.getDispatcher().register(Commands.literal("ah").then(admin));
    }

    private static void broadcastListings(ServerLevel level, AuctionHouseSavedData data) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            NetworkHandler.sendToPlayer(new SyncListingsPacket(data.getListings()), p);
        }
    }
}
