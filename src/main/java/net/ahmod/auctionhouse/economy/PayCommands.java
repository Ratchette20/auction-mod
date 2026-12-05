package net.ahmod.auctionhouse.economy;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /pay <player> <amount>, /balance [player], /bal [player]. Auto-registered. */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID)
public class PayCommands {

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();

        d.register(Commands.literal("pay")
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01, 1_000_000_000))
                                .executes(PayCommands::pay))));

        for (String name : new String[]{"balance", "bal"}) {
            LiteralArgumentBuilder<CommandSourceStack> b = Commands.literal(name);
            b.executes(PayCommands::ownBalance);
            b.then(Commands.argument("player", EntityArgument.player())
                    .requires(s -> s.hasPermission(2))
                    .executes(PayCommands::otherBalance));
            d.register(b);
        }
    }

    private static int pay(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer from = ctx.getSource().getPlayerOrException();
        ServerPlayer to = EntityArgument.getPlayer(ctx, "player");
        double amount = Math.round(DoubleArgumentType.getDouble(ctx, "amount") * 100.0) / 100.0;

        if (amount < 0.01) {
            ctx.getSource().sendFailure(Component.literal("Montant invalide."));
            return 0;
        }
        if (from.getUUID().equals(to.getUUID())) {
            ctx.getSource().sendFailure(Component.literal("Vous ne pouvez pas vous payer vous-même."));
            return 0;
        }
        if (!EconomyHelper.take(from, amount)) {
            ctx.getSource().sendFailure(Component.literal("Solde insuffisant (" + EconomyHelper.format(EconomyHelper.balance(from)) + ")."));
            return 0;
        }
        if (!EconomyHelper.add(to, amount)) {
            EconomyHelper.add(from, amount); // refund, should never happen
            ctx.getSource().sendFailure(Component.literal("Paiement impossible."));
            return 0;
        }
        from.sendSystemMessage(Component.literal("Vous avez envoyé " + EconomyHelper.format(amount)
                + " à " + to.getGameProfile().getName() + ".").withStyle(ChatFormatting.GREEN));
        to.sendSystemMessage(Component.literal("Vous avez reçu " + EconomyHelper.format(amount)
                + " de " + from.getGameProfile().getName() + ".").withStyle(ChatFormatting.GREEN));
        return 1;
    }

    private static int ownBalance(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        ctx.getSource().sendSuccess(() -> Component.literal("Solde : " + EconomyHelper.format(EconomyHelper.balance(p)))
                .withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int otherBalance(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
        ctx.getSource().sendSuccess(() -> Component.literal("Solde de " + p.getGameProfile().getName() + " : "
                + EconomyHelper.format(EconomyHelper.balance(p))).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }
}
