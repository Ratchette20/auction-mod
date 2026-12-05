package net.ahmod.auctionhouse.job;

import net.ahmod.auctionhouse.client.ClientJobData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Supplier;

/** Server -> client: all jobs with the player's progress and the reward table. */
public class JobsSyncPacket {

    public static class Entry {
        public String id = "";
        public String name = "";
        public int maxLevel;
        public boolean joined;
        public int level = 1;
        public double xp;
        public double xpNeeded;
        public final TreeMap<Integer, List<JobReward>> rewards = new TreeMap<>();
    }

    public final boolean open;
    public final int maxJobs;
    public final List<Entry> entries;

    public JobsSyncPacket(boolean open, int maxJobs, List<Entry> entries) {
        this.open = open;
        this.maxJobs = maxJobs;
        this.entries = entries;
    }

    public static void encode(JobsSyncPacket m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.open);
        buf.writeVarInt(m.maxJobs);
        buf.writeVarInt(m.entries.size());
        for (Entry e : m.entries) {
            buf.writeUtf(e.id, 64);
            buf.writeUtf(e.name, 64);
            buf.writeVarInt(e.maxLevel);
            buf.writeBoolean(e.joined);
            buf.writeVarInt(e.level);
            buf.writeDouble(e.xp);
            buf.writeDouble(e.xpNeeded);
            buf.writeVarInt(e.rewards.size());
            e.rewards.forEach((lvl, list) -> {
                buf.writeVarInt(lvl);
                buf.writeVarInt(list.size());
                for (JobReward r : list) r.write(buf);
            });
        }
    }

    public static JobsSyncPacket decode(FriendlyByteBuf buf) {
        boolean open = buf.readBoolean();
        int maxJobs = buf.readVarInt();
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Entry e = new Entry();
            e.id = buf.readUtf(64);
            e.name = buf.readUtf(64);
            e.maxLevel = buf.readVarInt();
            e.joined = buf.readBoolean();
            e.level = buf.readVarInt();
            e.xp = buf.readDouble();
            e.xpNeeded = buf.readDouble();
            int rc = buf.readVarInt();
            for (int j = 0; j < rc; j++) {
                int lvl = buf.readVarInt();
                int cnt = buf.readVarInt();
                List<JobReward> rewards = new ArrayList<>();
                for (int k = 0; k < cnt; k++) rewards.add(JobReward.read(buf));
                e.rewards.put(lvl, rewards);
            }
            list.add(e);
        }
        return new JobsSyncPacket(open, maxJobs, list);
    }

    public static void handle(JobsSyncPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientJobData.handle(m)));
        ctx.get().setPacketHandled(true);
    }
}
