package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.network.NetworkHandler;
import net.ahmod.auctionhouse.network.packets.OpenTradePacket;
import net.ahmod.auctionhouse.trade.TradeManager;
import net.ahmod.auctionhouse.trade.TradeSession;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /trade <player>  -> sends an invite (clickable to accept, expires after 60s)
 * /trade accept     -> accepts your most recent pending invite
 * /trade deny        -> declines it
 * /trade cancel      -> cancels your currently active trade (both sides get their offer back)
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class TradeCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> trade = Commands.literal("trade");

        trade.then(Commands.argument("player", EntityArgument.player())
                .executes(ctx -> {
                    ServerPlayer sender = ctx.getSource().getPlayerOrException();
                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");

                    if (target.getUUID().equals(sender.getUUID())) {
                        ctx.getSource().sendFailure(Component.literal("Vous ne pouvez pas échanger avec vous-même."));
                        return 0;
                    }
                    if (TradeManager.isInTrade(sender.getUUID()) || TradeManager.isInTrade(target.getUUID())) {
                        ctx.getSource().sendFailure(Component.literal("Un des deux joueurs est déjà en plein échange."));
                        return 0;
                    }

                    TradeManager.sendInvite(target.getUUID(), sender.getUUID());

                    sender.sendSystemMessage(Component.literal(
                            "Demande d'échange envoyée à " + target.getGameProfile().getName() + "."));

                    MutableComponent accept = Component.literal("[Cliquez ici pour accepter]")
                            .withStyle(Style.EMPTY.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/trade accept")));
                    target.sendSystemMessage(Component.literal(
                            sender.getGameProfile().getName() + " vous propose un échange ! ").append(accept));
                    return 1;
                }));

        trade.then(Commands.literal("accept").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            TradeManager.PendingInvite invite = TradeManager.takeValidInvite(player.getUUID());
            if (invite == null) {
                ctx.getSource().sendFailure(Component.literal("Vous n'avez aucune demande d'échange en attente."));
                return 0;
            }
            ServerPlayer inviter = ctx.getSource().getServer().getPlayerList().getPlayer(invite.inviterId());
            if (inviter == null) {
                ctx.getSource().sendFailure(Component.literal("Ce joueur n'est plus en ligne."));
                return 0;
            }
            if (TradeManager.isInTrade(player.getUUID()) || TradeManager.isInTrade(inviter.getUUID())) {
                ctx.getSource().sendFailure(Component.literal("Un des deux joueurs est déjà en plein échange."));
                return 0;
            }

            TradeSession session = TradeManager.startSession(inviter.getUUID(), player.getUUID());
            NetworkHandler.sendToPlayer(new OpenTradePacket(), inviter);
            NetworkHandler.sendToPlayer(new OpenTradePacket(), player);
            TradeManager.syncBoth(ctx.getSource().getServer(), session);
            return 1;
        }));

        trade.then(Commands.literal("deny").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            TradeManager.clearInvite(player.getUUID());
            player.sendSystemMessage(Component.literal("Demande d'échange refusée."));
            return 1;
        }));

        trade.then(Commands.literal("cancel").executes(ctx -> {
            ServerPlayer player = ctx.getSource().getPlayerOrException();
            TradeSession session = TradeManager.getSession(player.getUUID());
            if (session == null) {
                ctx.getSource().sendFailure(Component.literal("Vous n'êtes dans aucun échange."));
                return 0;
            }
            TradeManager.cancelSession(ctx.getSource().getServer(), session, "L'échange a été annulé.");
            return 1;
        }));

        event.getDispatcher().register(trade);
    }
}
