package net.ahmod.auctionhouse.command;

import com.mojang.brigadier.CommandDispatcher;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.ahmod.auctionhouse.client.gui.ShopScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.minecraft.commands.Commands.literal;

/** Client-only "/shop" command that opens the admin shop GUI locally, same pattern as "/ah". */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class ShopCommand {

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(literal("shop").executes(ctx -> {
            Minecraft.getInstance().setScreen(new ShopScreen());
            return 1;
        }));
    }
}
