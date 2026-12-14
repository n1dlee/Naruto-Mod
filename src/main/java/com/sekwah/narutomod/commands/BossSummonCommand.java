package com.sekwah.narutomod.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.sekwah.narutomod.entity.MangekyoBossVariant;
import com.sekwah.narutomod.entity.NarutoEntities;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

final class BossSummonCommand {
    private static final DynamicCommandExceptionType UNKNOWN = new DynamicCommandExceptionType(
            name -> Component.translatable("command.narutomod.summon.unknown", name));
    private static final SimpleCommandExceptionType UNLOADED = new SimpleCommandExceptionType(
            Component.translatable("command.narutomod.summon.unloaded"));
    private static final SimpleCommandExceptionType BLOCKED = new SimpleCommandExceptionType(
            Component.translatable("command.narutomod.summon.blocked"));
    private static final SimpleCommandExceptionType FAILED = new SimpleCommandExceptionType(
            Component.translatable("commands.summon.failed"));
    private static final List<String> NAMES = Stream.concat(Arrays.stream(MangekyoBossVariant.values())
            .map(boss -> boss == MangekyoBossVariant.NAGATO ? "pain" : boss.formId()), Stream.of("yahiko"))
            .sorted().toList();

    private BossSummonCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("summon").then(Commands.argument("boss", StringArgumentType.string())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(NAMES, builder))
                .executes(ctx -> summon(ctx.getSource(), StringArgumentType.getString(ctx, "boss"),
                        defaultPosition(ctx.getSource())))
                .then(Commands.argument("pos", Vec3Argument.vec3())
                        .executes(ctx -> summon(ctx.getSource(), StringArgumentType.getString(ctx, "boss"),
                                Vec3Argument.getVec3(ctx, "pos")))));
    }

    static List<String> names() {
        return NAMES;
    }

    static MangekyoBossVariant resolve(String name) {
        String key = name.strip().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (key) {
            case "pain", "yahiko", "deva_path", "пейн", "яхико" -> MangekyoBossVariant.NAGATO;
            case "конан" -> MangekyoBossVariant.KONAN;
            default -> MangekyoBossVariant.byFormId(key);
        };
    }

    private static Vec3 defaultPosition(CommandSourceStack source) {
        Vec3 at = source.getPosition();
        if (source.getEntity() == null) return at;
        return at.add(Vec3.directionFromRotation(0, source.getRotation().y).scale(4));
    }

    private static int summon(CommandSourceStack source, String name, Vec3 at) throws CommandSyntaxException {
        var variant = resolve(name);
        if (variant == null) throw UNKNOWN.create(name);
        var level = source.getLevel();
        var block = BlockPos.containing(at);
        if (!Level.isInSpawnableBounds(block) || level.isOutsideBuildHeight(block)
                || !level.getWorldBorder().isWithinBounds(block) || !level.hasChunkAt(block)) throw UNLOADED.create();

        var boss = NarutoEntities.MANGEKYO_BOSS.get().create(level);
        if (boss == null) throw FAILED.create();
        boss.applyVariant(variant);
        boss.moveTo(at.x, at.y, at.z, source.getRotation().y + 180f, 0f);
        if (!level.noCollision(boss)) throw BLOCKED.create();
        if (!level.addFreshEntity(boss)) throw FAILED.create();
        source.sendSuccess(() -> Component.translatable("commands.summon.success", boss.getDisplayName()), true);
        return Command.SINGLE_SUCCESS;
    }
}
