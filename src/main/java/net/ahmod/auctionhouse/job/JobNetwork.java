package net.ahmod.auctionhouse.job;

import net.ahmod.auctionhouse.AuctionHouseMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

/** Own network channel for the jobs system (no edit of NetworkHandler needed). Auto-registered. */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class JobNetwork {

    private static final String VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AuctionHouseMod.MOD_ID, "jobs"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(JobNetwork::register);
    }

    private static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, JobActionPacket.class,
                JobActionPacket::encode, JobActionPacket::decode, JobActionPacket::handle);
        CHANNEL.registerMessage(id++, JobsSyncPacket.class,
                JobsSyncPacket::encode, JobsSyncPacket::decode, JobsSyncPacket::handle);
    }

    public static void sendToPlayer(Object packet, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    /** Builds and sends the player's full job state. open=true also opens the GUI on the client. */
    public static void sendSync(ServerPlayer p, boolean open) {
        JobsSavedData d = JobsSavedData.get(p.server);
        JobsSavedData.PlayerData pd = d.data(p.getUUID());
        List<JobsSyncPacket.Entry> entries = new ArrayList<>();
        for (JobDefinition def : d.jobs.values()) {
            JobsSavedData.PlayerJob pj = pd.progress.get(def.id);
            int level = pj == null ? 1 : pj.level;
            double xp = pj == null ? 0 : pj.xp;
            JobsSyncPacket.Entry e = new JobsSyncPacket.Entry();
            e.id = def.id;
            e.name = def.displayName;
            e.maxLevel = def.maxLevel;
            e.joined = pd.joined.contains(def.id);
            e.level = level;
            e.xp = xp;
            e.xpNeeded = level >= def.maxLevel ? 0 : def.xpNeeded(level);
            def.rewards.forEach((lvl, list) -> e.rewards.put(lvl, new ArrayList<>(list)));
            entries.add(e);
        }
        sendToPlayer(new JobsSyncPacket(open, d.maxJobs, entries), p);
    }
}
