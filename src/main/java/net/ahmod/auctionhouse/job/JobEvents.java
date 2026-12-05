package net.ahmod.auctionhouse.job;

import net.ahmod.auctionhouse.AuctionHouseMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** XP gain from breaking blocks and killing mobs. Auto-registered. */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID)
public class JobEvents {

    /** Recently player-placed blocks: breaking them gives no XP (anti place/break farming). */
    private static final Set<String> PLACED = Collections.newSetFromMap(new LinkedHashMap<String, Boolean>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > 100_000;
        }
    });

    private static String key(LevelAccessor level, BlockPos pos) {
        String dim = level instanceof Level l ? l.dimension().location().toString() : "?";
        return dim + ":" + pos.asLong();
    }

    private static boolean hasAgeProperty(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals("age") && p instanceof IntegerProperty) return true;
        }
        return false;
    }

    /** Crops only give XP when fully grown. */
    private static boolean isMature(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p.getName().equals("age") && p instanceof IntegerProperty ip) {
                return state.getValue(ip) >= Collections.max(ip.getPossibleValues());
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)) return;
        if (hasAgeProperty(event.getPlacedBlock())) return; // crops must stay farmable
        PLACED.add(key(event.getLevel(), event.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp) || sp instanceof FakePlayer) return;
        if (sp.isCreative() || sp.isSpectator()) return;

        if (PLACED.remove(key(event.getLevel(), event.getPos()))) return;
        BlockState state = event.getState();
        if (!isMature(state)) return;

        var rl = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (rl == null) return;
        JobManager.addXp(sp, JobDefinition.SRC_BLOCK, rl.toString());
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof ServerPlayer sp) || sp instanceof FakePlayer) return;
        if (event.getEntity() instanceof Player) return; // no XP for killing players
        var rl = ForgeRegistries.ENTITY_TYPES.getKey(event.getEntity().getType());
        if (rl == null) return;
        JobManager.addXp(sp, JobDefinition.SRC_KILL, rl.toString());
    }
}
