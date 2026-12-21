package mt.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import mt.MTConstants;
import mt.config.MidnightThoughtsConfig;
import mt.network.packet.ComfortInfoPacket;
import mt.network.packet.SyncAchievementsPacket;
import mt.platform.MTNetwork;
import mt.server.AchievementDefinition;
import mt.server.AchievementLoader;
import mt.server.ComfortCalculator;
import mt.server.ConfigEditing;
import mt.server.MTServer;
import mt.server.UserContentInitializer;
import mt.server.WellRestedEffect;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

public final class MidnightThoughtsCommand {

    private static final TextColor BRAND = TextColor.fromRgb(MTConstants.BRAND_COLOR);
    private static final ChatFormatting TEXT = ChatFormatting.GRAY;
    private static final ChatFormatting VALUE = ChatFormatting.WHITE;
    private static final ChatFormatting NOTE = ChatFormatting.DARK_GRAY;
    private static final TextColor SECTION = TextColor.fromRgb(0x9DBFFF);
    private static final String INDENT = "  ";

    private MidnightThoughtsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("midnightthoughts")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("reload")
                                .executes(MidnightThoughtsCommand::reloadAll)
                                .then(Commands.literal("config").executes(MidnightThoughtsCommand::reloadConfig))
                                .then(Commands.literal("achievements").executes(MidnightThoughtsCommand::reloadAchievements))
                                .then(Commands.literal("content").executes(MidnightThoughtsCommand::reloadContent))
                                .then(Commands.literal("all").executes(MidnightThoughtsCommand::reloadAll)))
                        .then(Commands.literal("config")
                                .then(Commands.literal("recreate").executes(MidnightThoughtsCommand::recreateConfig)))
                        .then(Commands.literal("comfort")
                                .executes(MidnightThoughtsCommand::comfortDebug)
                                .then(Commands.argument("target", EntityArgument.player())
                                        .executes(MidnightThoughtsCommand::comfortDebugTarget)))
                        .then(Commands.literal("wellrested")
                                .then(Commands.literal("grant")
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .then(Commands.argument("level", IntegerArgumentType.integer(1, 5))
                                                        .executes(MidnightThoughtsCommand::wellRestedGrant))))
                                .then(Commands.literal("clear")
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(MidnightThoughtsCommand::wellRestedClear)))
                                .then(Commands.literal("info")
                                        .executes(MidnightThoughtsCommand::wellRestedInfo)
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(MidnightThoughtsCommand::wellRestedInfoTarget))))
        );
    }

    private static int reloadConfig(CommandContext<CommandSourceStack> ctx) {
        doReloadConfig(ctx.getSource().getServer());
        reply(ctx, text("Config reloaded and synced to all players."));
        return 1;
    }

    private static int recreateConfig(CommandContext<CommandSourceStack> ctx) {
        String backup = MidnightThoughtsConfig.recreate();
        if (backup == null) {
            fail(ctx, "Could not back up the current config, nothing was changed.");
            return 0;
        }
        MTServer.syncConfig(ctx.getSource().getServer());
        MutableComponent message = text("Config recreated with defaults and synced.");
        if (!backup.isEmpty()) message.append(text(" Previous file saved as ")).append(value(backup)).append(text("."));
        reply(ctx, message);
        return 1;
    }

    private static int reloadAchievements(CommandContext<CommandSourceStack> ctx) {
        int count = doReloadAchievements(ctx.getSource().getServer());
        reply(ctx, text("Reloaded ").append(value(count)).append(text(" achievements and synced them.")));
        return 1;
    }

    private static int reloadContent(CommandContext<CommandSourceStack> ctx) {
        doReloadContent(ctx.getSource().getServer());
        reply(ctx, text("Reloaded custom slides and synced them."));
        return 1;
    }

    private static int reloadAll(CommandContext<CommandSourceStack> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        doReloadConfig(server);
        int count = doReloadAchievements(server);
        doReloadContent(server);
        reply(ctx, text("Reloaded config, ").append(value(count)).append(text(" achievements and custom slides.")));
        return 1;
    }

    private static int comfortDebug(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        reportComfort(ctx.getSource(), ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static int comfortDebugTarget(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        reportComfort(ctx.getSource(), EntityArgument.getPlayer(ctx, "target"));
        return 1;
    }

    private static void reportComfort(CommandSourceStack src, ServerPlayer player) {
        ComfortCalculator.ComfortDebug d = ComfortCalculator.debug(player);
        line(src, header("Comfort Report: ", player));

        if (!d.enabled()) {
            line(src, warning("Comfort is disabled in the config."));
            return;
        }

        line(src, field("Scan radius", value(d.scanRadius())));
        line(src, section("Cozy"));
        for (int i = 0; i <= 4; i++) line(src, categoryLine(d, i));
        line(src, section("Unsettling"));
        for (int i = 5; i <= 7; i++) line(src, categoryLine(d, i));

        line(src, field("Total comfort", signed(d.total()).withStyle(ChatFormatting.BOLD)));
        line(src, statusLine("Nightmares", d.nightmare(), d.nightmareEnabled(), d.nightmareThreshold()));
        line(src, statusLine("Sleep blocked", d.sleepBlocked(), d.sleepBlockEnabled(), d.sleepBlockThreshold()));
    }

    private static MutableComponent categoryLine(ComfortCalculator.ComfortDebug d, int i) {
        boolean found = d.found()[i];
        MutableComponent icon = Component.literal(found ? "● " : "○ ")
                .withStyle(found ? ChatFormatting.GREEN : NOTE);
        MutableComponent label = Component.literal(displayName(ComfortInfoPacket.CATEGORIES[i]))
                .withStyle(found ? VALUE : TEXT);
        MutableComponent weight = found ? signed(d.weights()[i]) : note("-");
        return Component.literal(INDENT + INDENT).append(icon).append(label).append(" ").append(weight);
    }

    private static MutableComponent statusLine(String label, boolean active, boolean enabled, int threshold) {
        MutableComponent state = active
                ? Component.literal("yes").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
                : Component.literal("no").withStyle(ChatFormatting.GREEN);
        return field(label, state).append(note(enabled ? " (triggers at ≤ " + threshold + ")" : " (disabled)"));
    }

    private static String displayName(String id) {
        return switch (id) {
            case "lighting" -> "Lighting";
            case "carpet" -> "Soft flooring";
            case "furniture" -> "Furniture";
            case "decoration" -> "Decoration";
            case "structure" -> "Solid structure";
            case "macabre" -> "Macabre blocks";
            case "hostile" -> "Hostile blocks";
            case "dark" -> "Darkness";
            default -> id;
        };
    }

    private static int wellRestedGrant(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        if (!MidnightThoughtsConfig.getInstance().getWellRested().enabled) {
            fail(ctx, "Well Rested is disabled in the server config.");
            return 0;
        }

        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        int level = IntegerArgumentType.getInteger(ctx, "level");
        for (ServerPlayer player : targets) {
            WellRestedEffect.applyToPlayer(player, level);
        }
        reply(ctx, text("Granted Well Rested ").append(value("level " + level)).append(text(" to "))
                .append(players(targets)).append(text(".")));
        return targets.size();
    }

    private static int wellRestedClear(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer player : targets) {
            WellRestedEffect.clear(player);
        }
        reply(ctx, text("Cleared Well Rested from ").append(players(targets)).append(text(".")));
        return targets.size();
    }

    private static int wellRestedInfo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        reportWellRested(ctx.getSource(), ctx.getSource().getPlayerOrException());
        return 1;
    }

    private static int wellRestedInfoTarget(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        reportWellRested(ctx.getSource(), EntityArgument.getPlayer(ctx, "target"));
        return 1;
    }

    private static void reportWellRested(CommandSourceStack src, ServerPlayer player) {
        line(src, header("Well Rested: ", player));

        if (!MidnightThoughtsConfig.getInstance().getWellRested().enabled) {
            line(src, warning("Well Rested is disabled in the config."));
            return;
        }

        if (!WellRestedEffect.hasEffect(player)) {
            line(src, Component.literal(INDENT).append(note("No active effect.")));
            return;
        }

        int ticksRemaining = WellRestedEffect.getTicksRemaining(player);
        int totalTicks = WellRestedEffect.getTotalDurationTicksForPlayer(player);
        int phase = WellRestedEffect.getCurrentPhase(player);
        boolean mvp = WellRestedEffect.isMvp(player);

        line(src, field("Level", value(mvp ? "MVP" : String.valueOf(WellRestedEffect.getLevel(player)))));
        line(src, field("Phase", value((phase + 1) + " / 3")));
        line(src, field("Time left", value(formatTicks(ticksRemaining))).append(note(" (" + ticksRemaining + " ticks)")));
        line(src, field("Duration", value(formatTicks(totalTicks))).append(note(" (" + totalTicks + " ticks)")));

        if (ticksRemaining > totalTicks) {
            line(src, warning("Time left exceeds the duration, it will be trimmed next tick."));
        }
    }

    private static String formatTicks(int ticks) {
        int totalSeconds = ticks / 20;
        return totalSeconds / 60 + ":" + String.format(Locale.ROOT, "%02d", totalSeconds % 60);
    }

    private static void doReloadConfig(MinecraftServer server) {
        MidnightThoughtsConfig.reload();
        MTServer.syncConfig(server);
    }

    private static int doReloadAchievements(MinecraftServer server) {
        List<AchievementDefinition> achievements = AchievementLoader.reload();
        ConfigEditing.changed(server);
        MTNetwork.sendToAll(server, new SyncAchievementsPacket(achievements));
        return achievements.size();
    }

    private static void doReloadContent(MinecraftServer server) {
        UserContentInitializer.writeDefaultFiles();
        UserContentInitializer.invalidateCache();
        ConfigEditing.changed(server);
        MTNetwork.sendToAll(server, UserContentInitializer.buildPacket());
    }

    private static MutableComponent prefix() {
        return Component.literal("[Midnight Thoughts] ").withStyle(style -> style.withColor(BRAND));
    }

    private static MutableComponent text(String text) {
        return Component.literal(text).withStyle(TEXT);
    }

    private static MutableComponent value(Object value) {
        return Component.literal(String.valueOf(value)).withStyle(VALUE);
    }

    private static MutableComponent note(String text) {
        return Component.literal(text).withStyle(NOTE);
    }

    private static MutableComponent signed(int number) {
        ChatFormatting color = number > 0 ? ChatFormatting.GREEN : number < 0 ? ChatFormatting.RED : ChatFormatting.YELLOW;
        return Component.literal((number > 0 ? "+" : "") + number).withStyle(color);
    }

    private static MutableComponent header(String title, ServerPlayer player) {
        return prefix().append(text(title)).append(value(player.getName().getString()));
    }

    private static MutableComponent section(String title) {
        return Component.literal(INDENT + title).withStyle(style -> style.withColor(SECTION));
    }

    private static MutableComponent field(String label, MutableComponent content) {
        return Component.literal(INDENT).append(text(label + ": ")).append(content);
    }

    private static MutableComponent warning(String message) {
        return Component.literal(INDENT + message).withStyle(ChatFormatting.YELLOW);
    }

    private static MutableComponent players(Collection<ServerPlayer> targets) {
        if (targets.size() == 1) return value(targets.iterator().next().getName().getString());
        return value(targets.size()).append(text(" players"));
    }

    private static void line(CommandSourceStack src, Component line) {
        src.sendSuccess(() -> line, false);
    }

    private static void reply(CommandContext<CommandSourceStack> ctx, MutableComponent message) {
        ctx.getSource().sendSuccess(() -> prefix().append(message), true);
    }

    private static void fail(CommandContext<CommandSourceStack> ctx, String message) {
        ctx.getSource().sendFailure(prefix().append(Component.literal(message).withStyle(ChatFormatting.RED)));
    }
}
