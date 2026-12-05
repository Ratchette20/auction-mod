package net.ahmod.auctionhouse.job;

import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: join or leave a job. */
public class JobActionPacket {

    private final boolean join;
    private final String jobId;

    public JobActionPacket(boolean join, String jobId) {
        this.join = join;
        this.jobId = jobId;
    }

    public static void encode(JobActionPacket m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.join);
        buf.writeUtf(m.jobId, 64);
    }

    public static JobActionPacket decode(FriendlyByteBuf buf) {
        return new JobActionPacket(buf.readBoolean(), buf.readUtf(64));
    }

    public static void handle(JobActionPacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer p = ctx.get().getSender();
            if (p == null) return;
            String err = m.join ? JobManager.join(p, m.jobId) : JobManager.leave(p, m.jobId);
            if (err != null) p.sendSystemMessage(Component.literal(err).withStyle(ChatFormatting.RED));
            JobNetwork.sendSync(p, false);
        });
        ctx.get().setPacketHandled(true);
    }
}
