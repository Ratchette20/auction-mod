package net.ahmod.auctionhouse.job;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** One reward given when a player reaches a level in a job. */
public class JobReward {

    public enum Type { MONEY, ITEM, COMMAND }

    public final Type type;
    /** Money amount (MONEY only). */
    public final double amount;
    /** Item registry id (ITEM) or command without the leading slash (COMMAND). */
    public final String id;
    /** Item count (ITEM only). */
    public final int count;

    private JobReward(Type type, double amount, String id, int count) {
        this.type = type;
        this.amount = amount;
        this.id = id;
        this.count = count;
    }

    public static JobReward money(double amount) { return new JobReward(Type.MONEY, amount, "", 0); }
    public static JobReward item(String itemId, int count) { return new JobReward(Type.ITEM, 0, itemId, count); }
    public static JobReward command(String command) { return new JobReward(Type.COMMAND, 0, command, 0); }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("type", type.name());
        t.putDouble("amount", amount);
        t.putString("id", id);
        t.putInt("count", count);
        return t;
    }

    public static JobReward load(CompoundTag t) {
        Type type;
        try { type = Type.valueOf(t.getString("type")); } catch (IllegalArgumentException e) { type = Type.MONEY; }
        return new JobReward(type, t.getDouble("amount"), t.getString("id"), t.getInt("count"));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeEnum(type);
        buf.writeDouble(amount);
        // Commands are never sent to clients (they may contain sensitive info).
        buf.writeUtf(type == Type.COMMAND ? "" : id, 256);
        buf.writeVarInt(count);
    }

    public static JobReward read(FriendlyByteBuf buf) {
        Type type = buf.readEnum(Type.class);
        double amount = buf.readDouble();
        String id = buf.readUtf(256);
        int count = buf.readVarInt();
        return new JobReward(type, amount, id, count);
    }
}
