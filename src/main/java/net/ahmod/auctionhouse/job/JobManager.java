package net.ahmod.auctionhouse.job;

import net.ahmod.auctionhouse.economy.EconomyHelper;
import net.ahmod.auctionhouse.job.JobsSavedData.PlayerData;
import net.ahmod.auctionhouse.job.JobsSavedData.PlayerJob;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** All the job logic: joining, XP, level-ups and rewards. Server side only. */
public final class JobManager {

    private JobManager() {}

    // ------------------------------------------------------------------ join / leave
    /** @return null if OK, otherwise an error message. */
    public static String join(ServerPlayer p, String jobId) {
        JobsSavedData d = JobsSavedData.get(p.server);
        if (!d.jobs.containsKey(jobId)) return "Ce métier n'existe pas.";
        PlayerData pd = d.data(p.getUUID());
        if (pd.joined.contains(jobId)) return "Vous exercez déjà ce métier.";
        if (pd.joined.size() >= d.maxJobs) return "Vous ne pouvez exercer que " + d.maxJobs + " métier(s) à la fois.";
        pd.joined.add(jobId);
        pd.job(jobId); // make sure progress exists
        d.setDirty();
        return null;
    }

    public static String leave(ServerPlayer p, String jobId) {
        JobsSavedData d = JobsSavedData.get(p.server);
        PlayerData pd = d.data(p.getUUID());
        if (!pd.joined.remove(jobId)) return "Vous n'exercez pas ce métier.";
        d.setDirty(); // progress is kept
        return null;
    }

    // ------------------------------------------------------------------ XP
    public static void addXp(ServerPlayer p, String sourceType, String key) {
        JobsSavedData d = JobsSavedData.get(p.server);
        PlayerData pd = d.players.get(p.getUUID());
        if (pd == null || pd.joined.isEmpty()) return;
        for (String id : new ArrayList<>(pd.joined)) {
            JobDefinition def = d.jobs.get(id);
            if (def == null) continue;
            double xp = def.xpFor(sourceType, key);
            if (xp > 0) grantXp(p, d, def, pd.job(id), xp, true);
        }
    }

    /** Gives XP and handles level-ups (and the rewards of every level passed). */
    public static void grantXp(ServerPlayer p, JobsSavedData d, JobDefinition def, PlayerJob pj, double xp, boolean actionbar) {
        if (pj.level >= def.maxLevel) return;
        pj.xp += xp;
        while (pj.level < def.maxLevel && pj.xp >= def.xpNeeded(pj.level)) {
            pj.xp -= def.xpNeeded(pj.level);
            pj.level++;
            onLevelUp(p, def, pj);
        }
        if (pj.level >= def.maxLevel) pj.xp = 0;
        d.setDirty();
        if (actionbar) {
            String bar = def.displayName + " Niv." + pj.level + "  +" + trim(xp) + " XP"
                    + (pj.level >= def.maxLevel ? "  (MAX)" : "  (" + trim(pj.xp) + "/" + trim(def.xpNeeded(pj.level)) + ")");
            p.displayClientMessage(Component.literal(bar).withStyle(ChatFormatting.GOLD), true);
        }
    }

    private static void onLevelUp(ServerPlayer p, JobDefinition def, PlayerJob pj) {
        p.sendSystemMessage(Component.literal("★ Métier " + def.displayName + " : niveau " + pj.level + " atteint !")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
        if (pj.level <= pj.rewardedLevel) return; // already rewarded earlier (e.g. after an admin level reset)
        pj.rewardedLevel = pj.level;
        List<JobReward> list = def.rewards.get(pj.level);
        if (list == null) return;
        for (JobReward r : list) giveReward(p, r);
    }

    // ------------------------------------------------------------------ rewards
    public static void giveReward(ServerPlayer p, JobReward r) {
        switch (r.type) {
            case MONEY -> {
                if (r.amount > 0 && EconomyHelper.add(p, r.amount)) {
                    p.sendSystemMessage(Component.literal("  Récompense : +" + EconomyHelper.format(r.amount))
                            .withStyle(ChatFormatting.YELLOW));
                }
            }
            case ITEM -> {
                ResourceLocation rl = ResourceLocation.tryParse(r.id);
                Item item = rl == null ? null : ForgeRegistries.ITEMS.getValue(rl);
                if (item == null || r.count <= 0) return;
                int left = r.count;
                while (left > 0) {
                    ItemStack st = new ItemStack(item, Math.min(left, item.getMaxStackSize(new ItemStack(item))));
                    left -= st.getCount();
                    ItemStack toGive = st.copy();
                    if (!p.getInventory().add(toGive)) p.drop(toGive, false);
                }
                p.sendSystemMessage(Component.literal("  Récompense : " + r.count + "x ")
                        .append(new ItemStack(item).getHoverName()).withStyle(ChatFormatting.YELLOW));
            }
            case COMMAND -> {
                MinecraftServer server = p.server;
                String cmd = r.id.replace("%player%", p.getGameProfile().getName());
                server.getCommands().performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), cmd);
            }
        }
    }

    // ------------------------------------------------------------------ admin helpers
    public static void setLevel(JobsSavedData d, JobDefinition def, PlayerJob pj, int level) {
        pj.level = Math.max(1, Math.min(def.maxLevel, level));
        pj.xp = 0;
        // No rewards are given by an admin level change, and they are never given twice.
        pj.rewardedLevel = Math.max(pj.rewardedLevel, pj.level);
        d.setDirty();
    }

    public static String trim(double v) {
        return v == Math.floor(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.1f", v);
    }
}
