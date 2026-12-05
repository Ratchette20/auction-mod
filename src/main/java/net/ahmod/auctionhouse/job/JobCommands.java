package net.ahmod.auctionhouse.job;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.ahmod.auctionhouse.AuctionHouseMod;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Player commands (/jobs, /jobs join|leave) and the admin tree /ah admin job ...
 * The admin tree is merged by Brigadier into your existing /ah admin tree.
 */
@Mod.EventBusSubscriber(modid = AuctionHouseMod.MOD_ID)
public class JobCommands {

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        CommandBuildContext bctx = event.getBuildContext();

        // ---- player side
        LiteralArgumentBuilder<CommandSourceStack> jobs = Commands.literal("jobs");
        jobs.executes(c -> {
            JobNetwork.sendSync(c.getSource().getPlayerOrException(), true);
            return 1;
        });
        jobs.then(Commands.literal("join").then(jobIdArg("job").executes(c -> joinLeave(c, true))));
        jobs.then(Commands.literal("leave").then(jobIdArg("job").executes(c -> joinLeave(c, false))));
        d.register(jobs);

        // ---- admin side: /ah admin job ...
        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(s -> s.hasPermission(2))
                .then(buildAdminJob(bctx));
        d.register(Commands.literal("ah").then(admin));
    }

    // ================================================================== helpers
    private static RequiredArgumentBuilder<CommandSourceStack, String> jobIdArg(String name) {
        return Commands.argument(name, StringArgumentType.word()).suggests((c, b) ->
                SharedSuggestionProvider.suggest(JobsSavedData.get(c.getSource().getServer()).jobs.keySet(), b));
    }

    private static JobDefinition def(CommandContext<CommandSourceStack> c, String arg) {
        String id = StringArgumentType.getString(c, arg).toLowerCase(Locale.ROOT);
        JobDefinition def = JobsSavedData.get(c.getSource().getServer()).jobs.get(id);
        if (def == null) c.getSource().sendFailure(Component.literal("Métier inconnu : " + id));
        return def;
    }

    private static void ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GREEN), true);
    }

    private static int joinLeave(CommandContext<CommandSourceStack> c, boolean join) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "job").toLowerCase(Locale.ROOT);
        String err = join ? JobManager.join(p, id) : JobManager.leave(p, id);
        if (err != null) {
            c.getSource().sendFailure(Component.literal(err));
            return 0;
        }
        ok(c, (join ? "Vous exercez maintenant le métier " : "Vous avez quitté le métier ") + id + ".");
        JobNetwork.sendSync(p, false);
        return 1;
    }

    // ================================================================== admin tree
    private static LiteralArgumentBuilder<CommandSourceStack> buildAdminJob(CommandBuildContext bctx) {
        LiteralArgumentBuilder<CommandSourceStack> job = Commands.literal("job");

        // list
        job.then(Commands.literal("list").executes(c -> {
            JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
            c.getSource().sendSuccess(() -> Component.literal("Métiers (" + d.jobs.size() + ") - max par joueur : " + d.maxJobs), false);
            for (JobDefinition j : d.jobs.values()) {
                c.getSource().sendSuccess(() -> Component.literal(" - " + j.id + " (" + j.displayName + ") niv.max " + j.maxLevel
                        + ", XP " + JobManager.trim(j.xpBase) + "+" + JobManager.trim(j.xpPerLevel) + "/niv, "
                        + j.blockXp.size() + " blocs, " + j.killXp.size() + " mobs, " + j.rewards.size() + " paliers"), false);
            }
            return d.jobs.size();
        }));

        // create <id> <name>
        job.then(Commands.literal("create").then(Commands.argument("id", StringArgumentType.word())
                .then(Commands.argument("name", StringArgumentType.string()).executes(c -> {
                    JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
                    String id = StringArgumentType.getString(c, "id").toLowerCase(Locale.ROOT);
                    if (d.jobs.containsKey(id)) {
                        c.getSource().sendFailure(Component.literal("Ce métier existe déjà."));
                        return 0;
                    }
                    d.jobs.put(id, new JobDefinition(id, StringArgumentType.getString(c, "name")));
                    d.setDirty();
                    ok(c, "Métier créé : " + id);
                    return 1;
                }))));

        // delete <id>
        job.then(Commands.literal("delete").then(jobIdArg("job").executes(c -> {
            JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
            String id = StringArgumentType.getString(c, "job").toLowerCase(Locale.ROOT);
            if (d.jobs.remove(id) == null) {
                c.getSource().sendFailure(Component.literal("Métier inconnu."));
                return 0;
            }
            d.players.values().forEach(pd -> { pd.joined.remove(id); pd.progress.remove(id); });
            d.setDirty();
            ok(c, "Métier supprimé : " + id);
            return 1;
        })));

        // rename <id> <name>
        job.then(Commands.literal("rename").then(jobIdArg("job")
                .then(Commands.argument("name", StringArgumentType.string()).executes(c -> {
                    JobDefinition j = def(c, "job");
                    if (j == null) return 0;
                    j.displayName = StringArgumentType.getString(c, "name");
                    JobsSavedData.get(c.getSource().getServer()).setDirty();
                    ok(c, "Nom modifié.");
                    return 1;
                }))));

        // maxlevel <id> <n>
        job.then(Commands.literal("maxlevel").then(jobIdArg("job")
                .then(Commands.argument("level", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    JobDefinition j = def(c, "job");
                    if (j == null) return 0;
                    j.maxLevel = IntegerArgumentType.getInteger(c, "level");
                    JobsSavedData.get(c.getSource().getServer()).setDirty();
                    ok(c, "Niveau max de " + j.id + " : " + j.maxLevel);
                    return 1;
                }))));

        // xpformula <id> <base> <perLevel>
        job.then(Commands.literal("xpformula").then(jobIdArg("job")
                .then(Commands.argument("base", DoubleArgumentType.doubleArg(1, 1_000_000))
                        .then(Commands.argument("perLevel", DoubleArgumentType.doubleArg(0, 1_000_000)).executes(c -> {
                            JobDefinition j = def(c, "job");
                            if (j == null) return 0;
                            j.xpBase = DoubleArgumentType.getDouble(c, "base");
                            j.xpPerLevel = DoubleArgumentType.getDouble(c, "perLevel");
                            JobsSavedData.get(c.getSource().getServer()).setDirty();
                            ok(c, "XP pour passer du niveau L à L+1 = " + JobManager.trim(j.xpBase) + " + " + JobManager.trim(j.xpPerLevel) + " x (L-1)");
                            return 1;
                        })))));

        // maxjobs <n>
        job.then(Commands.literal("maxjobs").then(Commands.argument("n", IntegerArgumentType.integer(1, 50)).executes(c -> {
            JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
            d.maxJobs = IntegerArgumentType.getInteger(c, "n");
            d.setDirty();
            ok(c, "Métiers max par joueur : " + d.maxJobs);
            return 1;
        })));

        job.then(buildSource());
        job.then(buildReward(bctx));
        job.then(buildPlayerTools());
        return job;
    }

    // ------------------------------------------------------------------ source
    private static LiteralArgumentBuilder<CommandSourceStack> buildSource() {
        LiteralArgumentBuilder<CommandSourceStack> source = Commands.literal("source");

        // source add <job> block|kill <id> <xp>
        LiteralArgumentBuilder<CommandSourceStack> add = Commands.literal("add");
        RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> blockId = Commands.argument("target", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ForgeRegistries.BLOCKS.getKeys(), b));
        blockId.then(Commands.argument("xp", DoubleArgumentType.doubleArg(0.01, 100000)).executes(c -> setSource(c, JobDefinition.SRC_BLOCK, true)));
        RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> mobId = Commands.argument("target", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ForgeRegistries.ENTITY_TYPES.getKeys(), b));
        mobId.then(Commands.argument("xp", DoubleArgumentType.doubleArg(0.01, 100000)).executes(c -> setSource(c, JobDefinition.SRC_KILL, true)));
        add.then(jobIdArg("job").then(Commands.literal("block").then(blockId)).then(Commands.literal("kill").then(mobId)));
        source.then(add);

        // source remove <job> block|kill <id>
        LiteralArgumentBuilder<CommandSourceStack> remove = Commands.literal("remove");
        RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> rb = Commands.argument("target", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ForgeRegistries.BLOCKS.getKeys(), b))
                .executes(c -> setSource(c, JobDefinition.SRC_BLOCK, false));
        RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> rm = Commands.argument("target", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(ForgeRegistries.ENTITY_TYPES.getKeys(), b))
                .executes(c -> setSource(c, JobDefinition.SRC_KILL, false));
        remove.then(jobIdArg("job").then(Commands.literal("block").then(rb)).then(Commands.literal("kill").then(rm)));
        source.then(remove);

        // source list <job>
        source.then(Commands.literal("list").then(jobIdArg("job").executes(c -> {
            JobDefinition j = def(c, "job");
            if (j == null) return 0;
            c.getSource().sendSuccess(() -> Component.literal("Sources de XP de " + j.id + " :"), false);
            for (Map.Entry<String, Double> e : j.blockXp.entrySet())
                c.getSource().sendSuccess(() -> Component.literal(" bloc " + e.getKey() + " : " + JobManager.trim(e.getValue()) + " XP"), false);
            for (Map.Entry<String, Double> e : j.killXp.entrySet())
                c.getSource().sendSuccess(() -> Component.literal(" mob  " + e.getKey() + " : " + JobManager.trim(e.getValue()) + " XP"), false);
            return 1;
        })));
        return source;
    }

    private static int setSource(CommandContext<CommandSourceStack> c, String type, boolean add) {
        JobDefinition j = def(c, "job");
        if (j == null) return 0;
        ResourceLocation rl = ResourceLocationArgument.getId(c, "target");
        boolean known = JobDefinition.SRC_BLOCK.equals(type)
                ? ForgeRegistries.BLOCKS.containsKey(rl) : ForgeRegistries.ENTITY_TYPES.containsKey(rl);
        java.util.Map<String, Double> map = JobDefinition.SRC_BLOCK.equals(type) ? j.blockXp : j.killXp;
        if (add) {
            if (!known) {
                c.getSource().sendFailure(Component.literal("Identifiant inconnu : " + rl));
                return 0;
            }
            double xp = DoubleArgumentType.getDouble(c, "xp");
            map.put(rl.toString(), xp);
            ok(c, j.id + " : " + type + " " + rl + " = " + JobManager.trim(xp) + " XP");
        } else {
            if (map.remove(rl.toString()) == null) {
                c.getSource().sendFailure(Component.literal("Cette source n'existe pas."));
                return 0;
            }
            ok(c, "Source retirée : " + rl);
        }
        JobsSavedData.get(c.getSource().getServer()).setDirty();
        return 1;
    }

    // ------------------------------------------------------------------ rewards
    private static LiteralArgumentBuilder<CommandSourceStack> buildReward(CommandBuildContext bctx) {
        LiteralArgumentBuilder<CommandSourceStack> reward = Commands.literal("reward");
        LiteralArgumentBuilder<CommandSourceStack> add = Commands.literal("add");

        // reward add money <job> <level> <amount>
        add.then(Commands.literal("money").then(jobIdArg("job")
                .then(Commands.argument("level", IntegerArgumentType.integer(2, 1000))
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01, 1_000_000_000)).executes(c ->
                                addReward(c, JobReward.money(DoubleArgumentType.getDouble(c, "amount"))))))));

        // reward add item <job> <level> <item> [count]
        add.then(Commands.literal("item").then(jobIdArg("job")
                .then(Commands.argument("level", IntegerArgumentType.integer(2, 1000))
                        .then(Commands.argument("item", ItemArgument.item(bctx))
                                .executes(c -> addItemReward(c, 1))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 2304))
                                        .executes(c -> addItemReward(c, IntegerArgumentType.getInteger(c, "count"))))))));

        // reward add command <job> <level> <command...>   (%player% = winner's name)
        add.then(Commands.literal("command").then(jobIdArg("job")
                .then(Commands.argument("level", IntegerArgumentType.integer(2, 1000))
                        .then(Commands.argument("command", StringArgumentType.greedyString()).executes(c -> {
                            String cmd = StringArgumentType.getString(c, "command");
                            if (cmd.startsWith("/")) cmd = cmd.substring(1);
                            return addReward(c, JobReward.command(cmd));
                        })))));
        reward.then(add);

        // reward clear <job> <level>
        reward.then(Commands.literal("clear").then(jobIdArg("job")
                .then(Commands.argument("level", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    JobDefinition j = def(c, "job");
                    if (j == null) return 0;
                    int lvl = IntegerArgumentType.getInteger(c, "level");
                    if (j.rewards.remove(lvl) == null) {
                        c.getSource().sendFailure(Component.literal("Aucune récompense à ce niveau."));
                        return 0;
                    }
                    JobsSavedData.get(c.getSource().getServer()).setDirty();
                    ok(c, "Récompenses du niveau " + lvl + " supprimées.");
                    return 1;
                }))));

        // reward list <job>
        reward.then(Commands.literal("list").then(jobIdArg("job").executes(c -> {
            JobDefinition j = def(c, "job");
            if (j == null) return 0;
            c.getSource().sendSuccess(() -> Component.literal("Récompenses de " + j.id + " :"), false);
            for (Map.Entry<Integer, List<JobReward>> e : j.rewards.entrySet()) {
                List<String> parts = new ArrayList<>();
                for (JobReward r : e.getValue()) {
                    switch (r.type) {
                        case MONEY -> parts.add(JobManager.trim(r.amount) + " $");
                        case ITEM -> parts.add(r.count + "x " + r.id);
                        case COMMAND -> parts.add("/" + r.id);
                    }
                }
                c.getSource().sendSuccess(() -> Component.literal(" niv." + e.getKey() + " : " + String.join(" ; ", parts)), false);
            }
            return j.rewards.size();
        })));
        return reward;
    }

    private static int addItemReward(CommandContext<CommandSourceStack> c, int count) {
        var input = net.minecraft.commands.arguments.item.ItemArgument.getItem(c, "item");
        ResourceLocation rl = ForgeRegistries.ITEMS.getKey(input.getItem());
        if (rl == null) return 0;
        return addReward(c, JobReward.item(rl.toString(), count));
    }

    private static int addReward(CommandContext<CommandSourceStack> c, JobReward r) {
        JobDefinition j = def(c, "job");
        if (j == null) return 0;
        int lvl = IntegerArgumentType.getInteger(c, "level");
        if (lvl > j.maxLevel) {
            c.getSource().sendFailure(Component.literal("Ce niveau dépasse le niveau max (" + j.maxLevel + ")."));
            return 0;
        }
        j.rewards.computeIfAbsent(lvl, k -> new ArrayList<>()).add(r);
        JobsSavedData.get(c.getSource().getServer()).setDirty();
        ok(c, "Récompense ajoutée au niveau " + lvl + " du métier " + j.id + ".");
        return 1;
    }

    // ------------------------------------------------------------------ player tools
    private static LiteralArgumentBuilder<CommandSourceStack> buildPlayerTools() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("player");

        // player setlevel <player> <job> <level>
        root.then(Commands.literal("setlevel").then(Commands.argument("player", EntityArgument.player())
                .then(jobIdArg("job").then(Commands.argument("level", IntegerArgumentType.integer(1, 1000)).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    JobDefinition j = def(c, "job");
                    if (j == null) return 0;
                    JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
                    JobManager.setLevel(d, j, d.data(p.getUUID()).job(j.id), IntegerArgumentType.getInteger(c, "level"));
                    JobNetwork.sendSync(p, false);
                    ok(c, p.getGameProfile().getName() + " : " + j.id + " niveau " + IntegerArgumentType.getInteger(c, "level"));
                    return 1;
                })))));

        // player addxp <player> <job> <xp>
        root.then(Commands.literal("addxp").then(Commands.argument("player", EntityArgument.player())
                .then(jobIdArg("job").then(Commands.argument("xp", DoubleArgumentType.doubleArg(0.01, 10_000_000)).executes(c -> {
                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                    JobDefinition j = def(c, "job");
                    if (j == null) return 0;
                    JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
                    JobManager.grantXp(p, d, j, d.data(p.getUUID()).job(j.id), DoubleArgumentType.getDouble(c, "xp"), false);
                    JobNetwork.sendSync(p, false);
                    ok(c, "XP ajoutée.");
                    return 1;
                })))));

        // player reset <player> [job]
        root.then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player())
                .executes(c -> reset(c, null))
                .then(jobIdArg("job").executes(c -> reset(c, StringArgumentType.getString(c, "job").toLowerCase(Locale.ROOT))))));
        return root;
    }

    private static int reset(CommandContext<CommandSourceStack> c, String jobId) throws CommandSyntaxException {
        ServerPlayer p = EntityArgument.getPlayer(c, "player");
        JobsSavedData d = JobsSavedData.get(c.getSource().getServer());
        JobsSavedData.PlayerData pd = d.data(p.getUUID());
        if (jobId == null) {
            pd.progress.clear();
            pd.joined.clear();
        } else {
            pd.progress.remove(jobId);
            pd.joined.remove(jobId);
        }
        d.setDirty();
        JobNetwork.sendSync(p, false);
        ok(c, "Progression réinitialisée pour " + p.getGameProfile().getName() + ".");
        return 1;
    }
}
