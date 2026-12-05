package net.ahmod.auctionhouse.job;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.*;

/** A job configured by the admins: XP sources, level curve and rewards per level. */
public class JobDefinition {

    public static final String SRC_BLOCK = "block";
    public static final String SRC_KILL = "kill";

    public final String id;
    public String displayName;
    public int maxLevel = 50;
    /** XP needed to go from level L to L+1 = xpBase + xpPerLevel * (L - 1). */
    public double xpBase = 100;
    public double xpPerLevel = 50;

    /** block registry id -> XP per block broken. */
    public final Map<String, Double> blockXp = new LinkedHashMap<>();
    /** entity type registry id -> XP per kill. */
    public final Map<String, Double> killXp = new LinkedHashMap<>();
    /** level -> rewards given when that level is reached. */
    public final TreeMap<Integer, List<JobReward>> rewards = new TreeMap<>();

    public JobDefinition(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public double xpNeeded(int level) {
        return Math.max(1.0, xpBase + xpPerLevel * (level - 1));
    }

    public double xpFor(String sourceType, String key) {
        Map<String, Double> map = SRC_BLOCK.equals(sourceType) ? blockXp : killXp;
        return map.getOrDefault(key, 0.0);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("name", displayName);
        t.putInt("maxLevel", maxLevel);
        t.putDouble("xpBase", xpBase);
        t.putDouble("xpPerLevel", xpPerLevel);
        t.put("blocks", saveMap(blockXp));
        t.put("kills", saveMap(killXp));
        ListTag rl = new ListTag();
        for (Map.Entry<Integer, List<JobReward>> e : rewards.entrySet()) {
            CompoundTag lt = new CompoundTag();
            lt.putInt("level", e.getKey());
            ListTag list = new ListTag();
            for (JobReward r : e.getValue()) list.add(r.save());
            lt.put("list", list);
            rl.add(lt);
        }
        t.put("rewards", rl);
        return t;
    }

    public static JobDefinition load(CompoundTag t) {
        JobDefinition d = new JobDefinition(t.getString("id"), t.getString("name"));
        d.maxLevel = Math.max(1, t.getInt("maxLevel"));
        d.xpBase = t.getDouble("xpBase");
        d.xpPerLevel = t.getDouble("xpPerLevel");
        loadMap(t.getList("blocks", Tag.TAG_COMPOUND), d.blockXp);
        loadMap(t.getList("kills", Tag.TAG_COMPOUND), d.killXp);
        ListTag rl = t.getList("rewards", Tag.TAG_COMPOUND);
        for (int i = 0; i < rl.size(); i++) {
            CompoundTag lt = rl.getCompound(i);
            List<JobReward> list = new ArrayList<>();
            ListTag l = lt.getList("list", Tag.TAG_COMPOUND);
            for (int j = 0; j < l.size(); j++) list.add(JobReward.load(l.getCompound(j)));
            d.rewards.put(lt.getInt("level"), list);
        }
        return d;
    }

    private static ListTag saveMap(Map<String, Double> map) {
        ListTag list = new ListTag();
        for (Map.Entry<String, Double> e : map.entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("k", e.getKey());
            c.putDouble("v", e.getValue());
            list.add(c);
        }
        return list;
    }

    private static void loadMap(ListTag list, Map<String, Double> map) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            map.put(c.getString("k"), c.getDouble("v"));
        }
    }
}
