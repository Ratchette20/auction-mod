package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.CommandDispatcher;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.client.gui.AuctionHouseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.commands.Commands.literal;

/**
 * Registers a client-only "/ah" command (and "/auctionhouse" alias) that simply opens the GUI locally.
 * No server round-trip is needed to open the screen; the screen requests its data over the network once open.
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class AuctionCommand {

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(literal("ah").executes(ctx -> {
            Minecraft.getInstance().setScreen(new AuctionHouseScreen());
            return 1;
        }));
        dispatcher.register(literal("auctionhouse").executes(ctx -> {
            Minecraft.getInstance().setScreen(new AuctionHouseScreen());
            return 1;
        }));
    }
}
