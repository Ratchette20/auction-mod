package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.economy.EconomyCapability;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.SyncBalancePacket;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Locale;

/**
 * Admin / cross-mod economy commands, registered as normal server commands (op level 2 by default)
 * so other mods, command blocks, or /function files can call them too:
 *
 *   /ecoadd <player> <amount>      -> credits the player
 *   /ecoremove <player> <amount>   -> debits the player (clamped at 0, never goes negative)
 *   /ecoset <player> <amount>      -> sets the balance to an exact value
 *   /ecobalance <player>           -> prints the player's current balance
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class EconomyCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("ecoadd")
                .requires(src -> src.hasPermission(2))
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

        dispatcher.register(Commands.literal("ecoremove")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01))
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    double amount = DoubleArgumentType.getDouble(ctx, "amount");
                                    target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> {
                                        eco.setBalance(eco.getBalance() - amount); // clamped at 0 internally
                                        NetworkHandler.sendToPlayer(new SyncBalancePacket(eco.getBalance()), target);
                                    });
                                    ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                            "Retiré %.2f $ à %s.", amount, target.getGameProfile().getName())), true);
                                    return 1;
                                }))));

        dispatcher.register(Commands.literal("ecoset")
                .requires(src -> src.hasPermission(2))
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

        dispatcher.register(Commands.literal("ecobalance")
                .requires(src -> src.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                            double[] balance = {0};
                            target.getCapability(EconomyCapability.ECONOMY).ifPresent(eco -> balance[0] = eco.getBalance());
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "%s possède %.2f $.", target.getGameProfile().getName(), balance[0])), false);
                            return 1;
                        })));
    }
}
