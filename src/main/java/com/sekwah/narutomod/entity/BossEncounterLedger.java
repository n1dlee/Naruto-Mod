package com.sekwah.narutomod.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.Function;

public final class BossEncounterLedger extends SavedData {
    public static final int EXCLUSION_RADIUS = 800;
    private final Map<UUID, Encounter> encounters = new HashMap<>();
    private final Map<TailedBeastVariant, UUID> bijuAppearances = new EnumMap<>(TailedBeastVariant.class);

    public static BossEncounterLedger of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BossEncounterLedger::read, BossEncounterLedger::new,
                "narutomod_boss_encounters");
    }

    public static BossEncounterLedger bijuHistory(ServerLevel level) {
        return of(level.getServer().overworld());
    }

    public boolean hasAppeared(TailedBeastVariant variant) {
        return this.bijuAppearances.containsKey(variant);
    }

    public boolean admitsBiju(TailedBeastVariant variant, UUID id) {
        UUID original = this.bijuAppearances.get(variant);
        return original == null || original.equals(id);
    }

    public boolean rememberBiju(TailedBeastVariant variant, UUID id) {
        UUID original = this.bijuAppearances.putIfAbsent(variant, id);
        if (original == null) this.setDirty();
        return original == null || original.equals(id);
    }

    public boolean available(BlockPos candidate, BlockPos player, Function<UUID, BlockPos> livePosition) {
        return blocker(candidate, player, livePosition).isEmpty();
    }

    public Optional<Blocker> blocker(BlockPos candidate, BlockPos player, Function<UUID, BlockPos> livePosition) {
        for (var entry : encounters.entrySet()) {
            BlockPos live = livePosition.apply(entry.getKey());
            BlockPos boss = live == null ? entry.getValue().position() : live;
            if (inRadius(boss, candidate) || inRadius(boss, player)) {
                return Optional.of(new Blocker(entry.getKey(), live != null));
            }
        }
        return Optional.empty();
    }

    public record Blocker(UUID id, boolean loaded) {}

    private static double horizontalDistanceSquared(BlockPos boss, BlockPos center) {
        double dx = (double) boss.getX() - center.getX();
        double dz = (double) boss.getZ() - center.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean inRadius(BlockPos boss, BlockPos center) {
        return horizontalDistanceSquared(boss, center) <= EXCLUSION_RADIUS * EXCLUSION_RADIUS;
    }

    public void record(UUID id, BlockPos pos) {
        record(id, pos, 0);
    }

    public void record(UUID id, BlockPos pos, int roamingTails) {
        var sighting = new Encounter(pos.immutable(), validTails(roamingTails));
        if (!sighting.equals(encounters.put(id, sighting))) {
            setDirty();
        }
    }

    public Optional<Sighting> closestRoamingBiju(BlockPos from, int rank, int range) {
        Sighting closest = null;
        double best = (double) range * range;
        for (Encounter entry : encounters.values()) {
            if (entry.roamingTails() == 0) {
                continue;
            }
            var beast = TailedBeastVariant.byId(entry.roamingTails() - 1);
            double distance = horizontalDistanceSquared(entry.position(), from);
            if (rank >= BossSpawnProgression.minimumRank(beast) && distance <= best) {
                best = distance;
                closest = new Sighting(entry.position(), beast);
            }
        }
        return Optional.ofNullable(closest);
    }

    private static int validTails(int tails) {
        return tails >= 1 && tails <= 8 ? tails : 0;
    }

    public record Sighting(BlockPos position, TailedBeastVariant variant) {}

    private record Encounter(BlockPos position, int roamingTails) {}

    public void release(UUID id) {
        if (encounters.remove(id) != null) {
            setDirty();
        }
    }

    public void releaseMissing(BiPredicate<UUID, BlockPos> confirmedMissing) {
        if (encounters.entrySet().removeIf(entry -> confirmedMissing.test(entry.getKey(), entry.getValue().position()))) {
            setDirty();
        }
    }

    public static BossEncounterLedger read(CompoundTag tag) {
        var ledger = new BossEncounterLedger();
        ListTag records = tag.getList("Bosses", Tag.TAG_COMPOUND);
        for (int i = 0; i < records.size(); i++) {
            CompoundTag row = records.getCompound(i);
            if (row.hasUUID("Id") && row.contains("Position", Tag.TAG_LONG)) {
                ledger.encounters.put(row.getUUID("Id"),
                        new Encounter(BlockPos.of(row.getLong("Position")), validTails(row.getInt("RoamingTails"))));
            }
        }
        if (tag.contains("BijuAppearances", Tag.TAG_COMPOUND)) {
            CompoundTag seen = tag.getCompound("BijuAppearances");
            for (var variant : TailedBeastVariant.values()) {
                if (seen.hasUUID(variant.getName())) ledger.bijuAppearances.put(variant, seen.getUUID(variant.getName()));
            }
        } else {
            ledger.encounters.entrySet().stream().filter(entry -> entry.getValue().roamingTails() > 0)
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> ledger.rememberBiju(TailedBeastVariant.byId(entry.getValue().roamingTails() - 1), entry.getKey()));
        }
        ledger.removeDuplicateBijuSightings();
        return ledger;
    }

    private void removeDuplicateBijuSightings() {
        if (this.encounters.entrySet().removeIf(entry -> {
            int tails = entry.getValue().roamingTails();
            return tails > 0 && !this.admitsBiju(TailedBeastVariant.byId(tails - 1), entry.getKey());
        })) this.setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        var records = new ListTag();
        encounters.forEach((id, encounter) -> {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            row.putLong("Position", encounter.position().asLong());
            row.putInt("RoamingTails", encounter.roamingTails());
            records.add(row);
        });
        tag.put("Bosses", records);
        var seen = new CompoundTag();
        this.bijuAppearances.forEach((variant, id) -> seen.putUUID(variant.getName(), id));
        tag.put("BijuAppearances", seen);
        return tag;
    }
}
