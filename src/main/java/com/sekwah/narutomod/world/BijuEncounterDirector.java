package com.sekwah.narutomod.world;

import com.sekwah.narutomod.NarutoMod;
import com.sekwah.narutomod.config.NarutoConfig;
import com.sekwah.narutomod.entity.BossEncounterLedger;
import com.sekwah.narutomod.entity.BossSpawnProgression;
import com.sekwah.narutomod.entity.NarutoEntities;
import com.sekwah.narutomod.entity.TailedBeastVariant;
import com.sekwah.narutomod.events.BossEncounterEvents;
import com.sekwah.narutomod.util.BijuRigGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

@Mod.EventBusSubscriber(modid = NarutoMod.MOD_ID)
public final class BijuEncounterDirector {
    private static final int ATTEMPTS_PER_CYCLE = 12;
    private static final int FIRST_DELAY = 20 * 15;
    private static final int RETRY_DELAY = 20 * 8;
    private static final int SIGHTING_COOLDOWN = 20 * 120;
    private static final Map<ServerLevel, State> STATES = new WeakHashMap<>();

    private BijuEncounterDirector() {}

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
                || !level.dimension().equals(Level.OVERWORLD) || level.getGameTime() % 20 != 0) {
            return;
        }
        State state = STATES.computeIfAbsent(level, ignored -> new State());
        if (disabledReason(level) != null) {
            return;
        }
        if (remainingRoaming(level) == 0) {
            state.last = Result.ROAMING_COMPLETE;
            state.nextAttempt = -1;
            return;
        }
        var eligible = level.players().stream()
                .filter(player -> BossSpawnProgression.rank(player) >= BossSpawnProgression.FIRST_BEAST_RANK)
                .toList();
        if (eligible.isEmpty()) {
            state.last = Result.NO_ELIGIBLE_PLAYER;
            state.nextAttempt = -1;
            return;
        }
        long now = level.getGameTime();
        if (state.nextAttempt < 0) {
            state.schedule(now, FIRST_DELAY);
            state.firstSearch = true;
        }
        if (now < state.nextAttempt) {
            return;
        }
        state.firstSearch = false;
        int first = level.random.nextInt(eligible.size());
        for (int attempt = 0; attempt < ATTEMPTS_PER_CYCLE; attempt++) {
            ServerPlayer player = eligible.get((first + attempt) % eligible.size());
            Result result = attemptEncounter(level, player, null);
            state.record(result);
            if (result == Result.SIGHTING) {
                state.schedule(now, SIGHTING_COOLDOWN);
                return;
            }
        }
        state.schedule(now, RETRY_DELAY);
    }

    private static Result attemptEncounter(ServerLevel level, ServerPlayer player, @Nullable TailedBeastVariant requested) {
        BlockPos anchor = player.blockPosition();
        var existing = BossEncounterEvents.blocker(level, anchor, anchor);
        if (existing.isPresent()) {
            return existing.get().loaded() ? Result.NEARBY_ENCOUNTER : Result.SAVED_ENCOUNTER;
        }
        int distance = 40 + level.random.nextInt(73);
        double angle = level.random.nextDouble() * (2 * Math.PI);
        int x = anchor.getX() + (int) Math.round(Math.cos(angle) * distance);
        int z = anchor.getZ() + (int) Math.round(Math.sin(angle) * distance);
        if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
            return Result.UNLOADED;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        var pos = new BlockPos(x, y, z);
        if (!level.isPositionEntityTicking(pos)) {
            return Result.UNLOADED;
        }
        var variant = selectHabitat(level, player, pos, requested);
        return variant == null ? Result.WRONG_HABITAT : place(level, player, pos, variant);
    }

    private static @Nullable TailedBeastVariant selectHabitat(ServerLevel level, ServerPlayer player, BlockPos pos,
                                                             @Nullable TailedBeastVariant requested) {
        var biome = level.getBiome(pos);
        if (requested != null) return BijuHabitats.matches(requested, biome) ? requested : null;
        var history = BossEncounterLedger.bijuHistory(level);
        int rank = BossSpawnProgression.rank(player);
        var pool = TailedBeastVariant.roaming().stream()
                .filter(variant -> !history.hasAppeared(variant) && rank >= BossSpawnProgression.minimumRank(variant)
                        && BijuHabitats.matches(variant, biome)).toList();
        return pool.isEmpty() ? null : pool.get(level.random.nextInt(pool.size()));
    }

    private static Result place(ServerLevel level, ServerPlayer player, BlockPos pos, TailedBeastVariant variant) {
        var history = BossEncounterLedger.bijuHistory(level);
        if (history.hasAppeared(variant)) return Result.ALREADY_APPEARED;
        if (!BossSpawnProgression.eligible(BossSpawnProgression.rank(player),
                BossSpawnProgression.minimumRank(variant), player.getX() - pos.getX() - .5,
                player.getY() - pos.getY(), player.getZ() - pos.getZ() - .5)) {
            return Result.NO_FIT;
        }
        AABB box = fitBox(pos, variant, player.getYRot());
        if (!fits(level, pos, box, variant.isAquatic())) {
            return Result.NO_FIT;
        }
        var blocking = BossEncounterEvents.blocker(level, pos, player.blockPosition());
        if (blocking.isPresent()) {
            return blocking.get().loaded() ? Result.NEARBY_ENCOUNTER : Result.SAVED_ENCOUNTER;
        }
        var beast = NarutoEntities.TAILED_BEAST.get().create(level);
        if (beast == null) {
            return Result.SPAWN_REJECTED;
        }
        beast.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, player.getYRot(), 0);
        beast.setYHeadRot(player.getYRot());
        beast.setYBodyRot(player.getYRot());
        beast.initializeEncounter(variant);
        if (!level.addFreshEntity(beast)) {
            return Result.SPAWN_REJECTED;
        }
        history.rememberBiju(variant, beast.getUUID());
        beast.playSound(variant.getRoar(), 5.0f, 1.0f);
        player.sendSystemMessage(variant == TailedBeastVariant.KURAMA
                ? Component.translatable("narutomod.encounter.biju.fox_memory")
                : Component.translatable("narutomod.encounter.biju.sighting", variant.getDisplayName()));
        return Result.SIGHTING;
    }

    public static boolean beginKuramaMemory(ServerPlayer player) {
        var level = player.serverLevel();
        if (disabledReason(level) != null) {
            player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_disabled"));
            return false;
        }
        if (BossSpawnProgression.rank(player) < BossSpawnProgression.minimumRank(TailedBeastVariant.KURAMA)) {
            player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_rank"));
            return false;
        }
        if (BossEncounterLedger.bijuHistory(level).hasAppeared(TailedBeastVariant.KURAMA)) {
            player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_used"));
            return false;
        }
        if (!BijuHabitats.matches(TailedBeastVariant.KURAMA, level.getBiome(player.blockPosition()))) {
            player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_biome"));
            return false;
        }
        for (int i = 0; i < ATTEMPTS_PER_CYCLE * 2; i++) {
            Result result = attemptEncounter(level, player, TailedBeastVariant.KURAMA);
            if (result == Result.SIGHTING) {
                return true;
            }
            if (result == Result.NEARBY_ENCOUNTER || result == Result.SAVED_ENCOUNTER) {
                player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_occupied"));
                return false;
            }
        }
        player.sendSystemMessage(Component.translatable("narutomod.encounter.biju.trial_terrain"));
        return false;
    }

    private static AABB fitBox(BlockPos pos, TailedBeastVariant variant, float yaw) {
        double halfWidth = variant.getWidth() / 2.0 + .25;
        double clearance = variant.isFlyer() ? 8.0 : 0.5;
        var feet = Vec3.atBottomCenterOf(pos);
        var body = new AABB(-halfWidth, 0, -halfWidth, halfWidth, variant.getHeight(), halfWidth).move(feet);
        var frame = new BijuRigGeometry.Frame(variant, yaw, 0, 0, new BijuRigGeometry.Stance(0, 0, false));
        return body.minmax(frame.headBounds(feet)).expandTowards(0, clearance, 0);
    }

    private static boolean fits(ServerLevel level, BlockPos pos, AABB box, boolean aquatic) {
        var min = BlockPos.containing(box.minX, box.minY, box.minZ);
        var max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        return !level.isOutsideBuildHeight(min) && !level.isOutsideBuildHeight(max)
                && level.hasChunksAt(min, max) && level.getWorldBorder().isWithinBounds(box)
                && !level.isCloseToVillage(pos, 2)
                && level.getNearestPlayer(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 32, true) == null
                && hasSupport(level, pos.below(), aquatic)
                && level.noCollision(box) && !level.containsAnyLiquid(box);
    }

    private static boolean hasSupport(ServerLevel level, BlockPos below, boolean aquatic) {
        var floor = level.getBlockState(below);
        return floor.isFaceSturdy(level, below, Direction.UP)
                || (aquatic && floor.getFluidState().is(FluidTags.WATER));
    }

    public static Component status(ServerLevel level) {
        String disabled = disabledReason(level);
        if (disabled != null) {
            return Component.literal("Biju: " + disabled);
        }
        State state = STATES.get(level);
        if (state == null) {
            return Component.literal("Biju: waiting for the first server tick");
        }
        long seconds = Math.max(0, state.nextAttempt - level.getGameTime() + 19) / 20;
        String phase = seconds == 0 ? state.last.toString() : "cooldown, last: " + state.last;
        return Component.literal("Biju: " + phase + " | remaining " + remainingRoaming(level)
                + "/8 | next check in " + seconds + " s | " + state.counts);
    }

    public static boolean hasSpawnPriority(ServerLevel level, BlockPos near) {
        State state = STATES.get(level);
        if (state == null || state.nextAttempt < 0 || disabledReason(level) != null) {
            return false;
        }
        long delay = state.nextAttempt - level.getGameTime();
        if (!state.firstSearch && (delay < -20 || delay > 20)) return false;
        int rank = BossSpawnProgression.nearbyRank(level, near, BossSpawnProgression.FIRST_BEAST_RANK);
        if (rank < BossSpawnProgression.FIRST_BEAST_RANK) return false;
        var history = BossEncounterLedger.bijuHistory(level);
        var biome = level.getBiome(near);
        return TailedBeastVariant.roaming().stream().anyMatch(variant -> !history.hasAppeared(variant)
                && rank >= BossSpawnProgression.minimumRank(variant) && BijuHabitats.matches(variant, biome));
    }

    private static long remainingRoaming(ServerLevel level) {
        var history = BossEncounterLedger.bijuHistory(level);
        return TailedBeastVariant.roaming().stream().filter(variant -> !history.hasAppeared(variant)).count();
    }

    private static String disabledReason(ServerLevel level) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return "wrong_dimension";
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return "peaceful";
        }
        if (!NarutoConfig.tailedBeastSpawnEnabled || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
            return "mob_spawning_disabled";
        }
        return null;
    }

    private enum Result {
        NO_ELIGIBLE_PLAYER, UNLOADED, NO_FIT, WRONG_HABITAT, NEARBY_ENCOUNTER, SAVED_ENCOUNTER,
        SPAWN_REJECTED, ALREADY_APPEARED, ROAMING_COMPLETE, SIGHTING;

        @Override
        public String toString() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final class State {
        private final Map<Result, Long> counts = new EnumMap<>(Result.class);
        private Result last = Result.NO_ELIGIBLE_PLAYER;
        private long nextAttempt = -1;
        private boolean firstSearch = true;

        private void schedule(long now, int delay) {
            nextAttempt = now + delay;
        }

        private void record(Result result) {
            counts.merge(result, 1L, Long::sum);
            last = result;
        }
    }
}
