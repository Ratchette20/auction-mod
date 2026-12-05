package net.ahmod.auctionhouse.job;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.*;

/**
 * Stores job definitions (edited by admins) and every player's progress.
 * Lives in the overworld data storage, so it survives deaths and restarts.
 */
public class JobsSavedData extends SavedData {

    private static final String NAME = "auctionhouse_jobs";

    public static class PlayerJob {
        public int level = 1;
        public double xp = 0;
        /** Highest level whose rewards were already given (prevents double rewards). */
        public int rewardedLevel = 1;
    }

    public static class PlayerData {
        public final Map<String, PlayerJob> progress = new HashMap<>();
        public final Set<String> joined = new LinkedHashSet<>();

        public PlayerJob job(String id) {
            return progress.computeIfAbsent(id, k -> new PlayerJob());
        }
    }

    public final Map<String, JobDefinition> jobs = new LinkedHashMap<>();
    public final Map<UUID, PlayerData> players = new HashMap<>();
    public int maxJobs = 2;
    private boolean seeded = false;

    public static JobsSavedData get(MinecraftServer server) {
        JobsSavedData d = server.overworld().getDataStorage()
                .computeIfAbsent(JobsSavedData::load, JobsSavedData::new, NAME);
        if (!d.seeded) {
            d.seedDefaults();
            d.seeded = true;
            d.setDirty();
        }
        return d;
    }

    public PlayerData data(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerData());
    }

    // ------------------------------------------------------------------ defaults
    private void seedDefaults() {
        JobDefinition miner = new JobDefinition("mineur", "Mineur");
        for (String b : new String[]{"stone", "deepslate", "coal_ore", "deepslate_coal_ore"}) miner.blockXp.put("minecraft:" + b, 1.0);
        for (String b : new String[]{"copper_ore", "iron_ore", "deepslate_iron_ore"}) miner.blockXp.put("minecraft:" + b, 4.0);
        for (String b : new String[]{"gold_ore", "redstone_ore", "lapis_ore", "deepslate_gold_ore"}) miner.blockXp.put("minecraft:" + b, 6.0);
        for (String b : new String[]{"diamond_ore", "deepslate_diamond_ore", "emerald_ore"}) miner.blockXp.put("minecraft:" + b, 15.0);
        addMilestones(miner);

        JobDefinition lumber = new JobDefinition("bucheron", "Bûcheron");
        for (String w : new String[]{"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry"})
            lumber.blockXp.put("minecraft:" + w + "_log", 2.0);
        addMilestones(lumber);

        JobDefinition farmer = new JobDefinition("fermier", "Fermier");
        for (String c : new String[]{"wheat", "carrots", "potatoes", "beetroots", "nether_wart"})
            farmer.blockXp.put("minecraft:" + c, 2.0);
        farmer.blockXp.put("minecraft:melon", 2.0);
        farmer.blockXp.put("minecraft:pumpkin", 2.0);
        addMilestones(farmer);

        JobDefinition hunter = new JobDefinition("chasseur", "Chasseur");
        for (String m : new String[]{"zombie", "skeleton", "spider", "creeper", "witch", "enderman"})
            hunter.killXp.put("minecraft:" + m, 5.0);
        for (String m : new String[]{"cow", "pig", "sheep", "chicken"}) hunter.killXp.put("minecraft:" + m, 1.0);
        addMilestones(hunter);

        for (JobDefinition d : List.of(miner, lumber, farmer, hunter)) jobs.put(d.id, d);
    }

    /** Default rewards: money every 5 levels. Admins can change everything with /ah admin job ... */
    private static void addMilestones(JobDefinition d) {
        for (int lvl = 5; lvl <= d.maxLevel; lvl += 5) {
            d.rewards.put(lvl, new ArrayList<>(List.of(JobReward.money(lvl * 100.0))));
        }
    }

    // ------------------------------------------------------------------ NBT
    public static JobsSavedData load(CompoundTag tag) {
        JobsSavedData d = new JobsSavedData();
        d.seeded = tag.getBoolean("seeded");
        d.maxJobs = tag.contains("maxJobs") ? tag.getInt("maxJobs") : 2;

        ListTag jl = tag.getList("jobs", Tag.TAG_COMPOUND);
        for (int i = 0; i < jl.size(); i++) {
            JobDefinition def = JobDefinition.load(jl.getCompound(i));
            d.jobs.put(def.id, def);
        }

        ListTag pl = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < pl.size(); i++) {
            CompoundTag pt = pl.getCompound(i);
            UUID id;
            try { id = UUID.fromString(pt.getString("uuid")); } catch (IllegalArgumentException e) { continue; }
            PlayerData pd = new PlayerData();
            ListTag joined = pt.getList("joined", Tag.TAG_STRING);
            for (int j = 0; j < joined.size(); j++) pd.joined.add(joined.getString(j));
            ListTag prog = pt.getList("progress", Tag.TAG_COMPOUND);
            for (int j = 0; j < prog.size(); j++) {
                CompoundTag c = prog.getCompound(j);
                PlayerJob pj = new PlayerJob();
                pj.level = Math.max(1, c.getInt("level"));
                pj.xp = c.getDouble("xp");
                pj.rewardedLevel = Math.max(1, c.getInt("rewarded"));
                pd.progress.put(c.getString("job"), pj);
            }
            d.players.put(id, pd);
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("seeded", seeded);
        tag.putInt("maxJobs", maxJobs);

        ListTag jl = new ListTag();
        for (JobDefinition def : jobs.values()) jl.add(def.save());
        tag.put("jobs", jl);

        ListTag pl = new ListTag();
        for (Map.Entry<UUID, PlayerData> e : players.entrySet()) {
            CompoundTag pt = new CompoundTag();
            pt.putString("uuid", e.getKey().toString());
            ListTag joined = new ListTag();
            for (String j : e.getValue().joined) joined.add(StringTag.valueOf(j));
            pt.put("joined", joined);
            ListTag prog = new ListTag();
            for (Map.Entry<String, PlayerJob> pe : e.getValue().progress.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.putString("job", pe.getKey());
                c.putInt("level", pe.getValue().level);
                c.putDouble("xp", pe.getValue().xp);
                c.putInt("rewarded", pe.getValue().rewardedLevel);
                prog.add(c);
            }
            pt.put("progress", prog);
            pl.add(pt);
        }
        tag.put("players", pl);
        return tag;
    }
}
