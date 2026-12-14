package com.sekwah.narutomod.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.sekwah.narutomod.capabilities.INinjaData;
import com.sekwah.narutomod.capabilities.NinjaCapabilityHandler;
import com.sekwah.narutomod.world.BijuEncounterDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.function.Consumer;

public class NinjaCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> ninja = Commands.literal("ninja")
                .requires(source -> source.hasPermission(2));
        ninja.then(BossSummonCommand.create());

        ninja.then(Commands.literal("get")
                .executes(ctx -> runForSelf(ctx.getSource(), data -> sendStats(ctx.getSource(), ctx.getSource().getPlayer(), data)))
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> {
                            ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                            return runForTarget(ctx.getSource(), target, data -> sendStats(ctx.getSource(), target, data));
                        })));

        ninja.then(Commands.literal("set")
                .then(Commands.literal("chakra")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0))
                                        .executes(ctx -> mutateTarget(ctx, "chakra",
                                                data -> data.setChakra(FloatArgumentType.getFloat(ctx, "amount")))))))
                .then(Commands.literal("stamina")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0))
                                        .executes(ctx -> mutateTarget(ctx, "stamina",
                                                data -> data.setStamina(FloatArgumentType.getFloat(ctx, "amount")))))))
                .then(Commands.literal("rank")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("rank", StringArgumentType.word())
                                        .executes(ctx -> {
                                            int rank = parseRank(StringArgumentType.getString(ctx, "rank"));
                                            if (rank < 0) {
                                                sendInvalid(ctx.getSource(), "rank", "academy, genin, chunin, jonin, kage");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "rank", data -> data.setNinjaRank(rank));
                                        }))))
                .then(Commands.literal("tier")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("tier", StringArgumentType.word())
                                        .executes(ctx -> {
                                            int tier = parseTier(StringArgumentType.getString(ctx, "tier"));
                                            if (tier < 0) {
                                                sendInvalid(ctx.getSource(), "tier", "low, mid, high");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "tier", data -> data.setRankTier(tier));
                                        }))))
                .then(Commands.literal("susanoo")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("colour", StringArgumentType.word())
                                        .executes(ctx -> {
                                            int colour = parseSusanooColor(
                                                    StringArgumentType.getString(ctx, "colour"));
                                            if (colour == -2) {
                                                sendInvalid(ctx.getSource(), "colour",
                                                        "canon, red, orange, gold, green, teal, blue, violet, purple, pink, white, black");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "susanoo",
                                                    data -> data.setSusanooColor(colour));
                                        }))))
                .then(Commands.literal("clan")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("clan", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String clan = parseClan(StringArgumentType.getString(ctx, "clan"));
                                            if (clan == null) {
                                                sendInvalid(ctx.getSource(), "clan", "uzumaki, uchiha, hyuga, nara, haruno, senju, akimichi, yamanaka, inuzuka, aburame, none");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "clan", data -> data.setClanId(clan));
                                        }))))
                .then(Commands.literal("contract")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("contract", StringArgumentType.word())
                                        .executes(ctx -> {
                                            // Signing a summoning contract. Until there is an
                                            // in-world scroll for it this is the only way to
                                            // hold one that is not simply inherited from a
                                            // clan, which is the point: a contract should be
                                            // something a ninja obtains, not something their
                                            // surname decides.
                                            String contract = StringArgumentType.getString(ctx, "contract")
                                                    .toLowerCase(java.util.Locale.ROOT);
                                            if (contract.equals("none")) {
                                                return mutateTarget(ctx, "summon contract",
                                                        data -> data.setSummonContract(""));
                                            }
                                            boolean known = false;
                                            for (com.sekwah.narutomod.entity.SummonBeastVariant variant
                                                    : com.sekwah.narutomod.entity.SummonBeastVariant.values()) {
                                                if (variant.getName().equals(contract)) {
                                                    known = true;
                                                    break;
                                                }
                                            }
                                            if (!known) {
                                                sendInvalid(ctx.getSource(), "contract",
                                                        "gamabunta, manda, katsuyu, enma, none");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "summon contract",
                                                    data -> data.setSummonContract(contract));
                                        }))))
                .then(Commands.literal("nature")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("nature", StringArgumentType.word())
                                        .executes(ctx -> {
                                            String nature = parseNature(StringArgumentType.getString(ctx, "nature"));
                                            if (nature == null) {
                                                sendInvalid(ctx.getSource(), "nature", "fire, water, wind, earth, lightning, none");
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "nature affinity", data -> data.setNatureAffinity(nature));
                                        }))))
                .then(Commands.literal("ninja")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> mutateTarget(ctx, "ninja mode",
                                                data -> data.setIsNinja(BoolArgumentType.getBool(ctx, "enabled"))))))));

        ninja.then(Commands.literal("add")
                .then(TrainingLoadoutCommand.add())
                .then(Commands.literal("chakra")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg())
                                        .executes(ctx -> mutateTarget(ctx, "chakra",
                                                data -> data.addChakra(FloatArgumentType.getFloat(ctx, "amount")))))))
                .then(Commands.literal("stamina")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg())
                                        .executes(ctx -> mutateTarget(ctx, "stamina",
                                                data -> data.addStamina(FloatArgumentType.getFloat(ctx, "amount")))))))
                .then(Commands.literal("xp")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0))
                                        .executes(ctx -> mutateTarget(ctx, "chakra XP",
                                                data -> data.addChakraXp(FloatArgumentType.getFloat(ctx, "amount"))))))));
        ninja.then(Commands.literal("remove").then(TrainingLoadoutCommand.remove()));

        // Grants bypass the rank slot cap on purpose: this is the operator override, and
        // being told "no free slot" by your own debug command would be useless.
        ninja.then(Commands.literal("element")
                .then(Commands.literal("add")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .suggests(ELEMENT_SUGGESTIONS)
                                        .executes(ctx -> {
                                            String element = StringArgumentType.getString(ctx, "element")
                                                    .toLowerCase(Locale.ROOT);
                                            if (!isValidElement(element)) {
                                                sendInvalid(ctx.getSource(), "element", String.join(", ", ELEMENTS));
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "element " + element,
                                                    data -> data.grantElement(element));
                                        }))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .suggests(ELEMENT_SUGGESTIONS)
                                        .executes(ctx -> {
                                            String element = StringArgumentType.getString(ctx, "element")
                                                    .toLowerCase(Locale.ROOT);
                                            if (!isValidElement(element)) {
                                                sendInvalid(ctx.getSource(), "element", String.join(", ", ELEMENTS));
                                                return 0;
                                            }
                                            return mutateTarget(ctx, "element " + element,
                                                    data -> data.removeElement(element));
                                        }))))
                .then(Commands.literal("level")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("element", StringArgumentType.word())
                                        .suggests(ELEMENT_SUGGESTIONS)
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 20))
                                                .executes(ctx -> {
                                                    String element = StringArgumentType.getString(ctx, "element")
                                                            .toLowerCase(Locale.ROOT);
                                                    if (!isValidElement(element)) {
                                                        sendInvalid(ctx.getSource(), "element",
                                                                String.join(", ", ELEMENTS));
                                                        return 0;
                                                    }
                                                    int level = IntegerArgumentType.getInteger(ctx, "level");
                                                    return mutateTarget(ctx, element + " mastery",
                                                            data -> {
                                                                // Grant first, so setting a level on a nature
                                                                // they lack just works instead of silently
                                                                // doing nothing.
                                                                data.grantElement(element);
                                                                data.setElementLevel(element, level);
                                                            });
                                                })))))
                .then(Commands.literal("list")
                        .then(Commands.argument("target", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
                                    return runForTarget(ctx.getSource(), target,
                                            data -> sendElements(ctx.getSource(), target, data));
                                }))));

        ninja.then(Commands.literal("reset")
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> mutateTarget(ctx, "ninja data", INinjaData::resetProgression))));

        ninja.then(Commands.literal("encounters").then(Commands.literal("status").executes(ctx -> {
            var source = ctx.getSource();
            source.sendSuccess(() -> BijuEncounterDirector.status(source.getLevel()), false);
            return Command.SINGLE_SUCCESS;
        })));

        dispatcher.register(ninja);
    }

    private static final String[] ELEMENTS = {"fire", "water", "earth", "wind", "lightning"};

    private static final SuggestionProvider<CommandSourceStack> ELEMENT_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(ELEMENTS, builder);

    private static boolean isValidElement(String element) {
        for (String valid : ELEMENTS) {
            if (valid.equals(element)) {
                return true;
            }
        }
        return false;
    }

    private static void sendElements(CommandSourceStack source, ServerPlayer target, INinjaData data) {
        StringBuilder summary = new StringBuilder();
        for (String element : data.getUnlockedElements()) {
            if (summary.length() > 0) {
                summary.append(", ");
            }
            summary.append(element).append(" Lv").append(data.getElementLevel(element));
        }
        String text = summary.length() == 0 ? "none" : summary.toString();
        source.sendSuccess(() -> Component.literal(target.getName().getString() + ": " + text)
                .withStyle(ChatFormatting.YELLOW), false);
    }

    private static int runForSelf(CommandSourceStack source, Consumer<INinjaData> consumer) {
        ServerPlayer player = source.getPlayer();
        return runForTarget(source, player, consumer);
    }

    private static int runForTarget(CommandSourceStack source, ServerPlayer target, Consumer<INinjaData> consumer) {
        target.getCapability(NinjaCapabilityHandler.NINJA_DATA).ifPresent(data -> consumer.accept(data));
        return Command.SINGLE_SUCCESS;
    }

    private static int mutateTarget(CommandContext<CommandSourceStack> ctx, String field, Consumer<INinjaData> mutation) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        return runForTarget(ctx.getSource(), target, data -> {
            mutation.accept(data);
            sendChanged(ctx.getSource(), target, field);
        });
    }

    private static void sendStats(CommandSourceStack source, ServerPlayer target, INinjaData data) {
        source.sendSuccess(() -> Component.translatable("commands.narutomod.ninja.get",
                target.getDisplayName(),
                formatFloat(data.getChakra()),
                formatFloat(data.getMaxChakra()),
                formatFloat(data.getStamina()),
                formatFloat(data.getMaxStamina()),
                formatFloat(data.getChakraXp()),
                rankName(data.getNinjaRank()),
                data.getClanId().isEmpty() ? "none" : data.getClanId(),
                String.valueOf(data.isNinjaModeEnabled())), false);
    }

    private static void sendChanged(CommandSourceStack source, ServerPlayer target, String field) {
        source.sendSuccess(() -> Component.translatable("commands.narutomod.ninja.changed",
                Component.literal(field).withStyle(ChatFormatting.YELLOW),
                target.getDisplayName()), true);
    }

    private static void sendInvalid(CommandSourceStack source, String field, String allowedValues) {
        source.sendFailure(Component.translatable("commands.narutomod.ninja.invalid",
                field,
                allowedValues));
    }

    private static String formatFloat(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String rankName(int rank) {
        return switch (rank) {
            case 1 -> "genin";
            case 2 -> "chunin";
            case 3 -> "jonin";
            case 4 -> "kage";
            default -> "academy";
        };
    }

    private static int parseRank(String rank) {
        return switch (rank.toLowerCase(Locale.ROOT)) {
            case "academy" -> 0;
            case "genin" -> 1;
            case "chunin" -> 2;
            case "jonin" -> 3;
            case "kage" -> 4;
            default -> -1;
        };
    }

    /** Named Susanoo shades, plus "canon" to hand the colour back to the wielder's form. */
    private static int parseSusanooColor(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "canon", "default", "none" -> -1;
            case "red" -> 0xE03A1E;
            case "orange" -> 0xF08A20;
            case "gold" -> 0xF5D040;
            case "green" -> 0x3FC94A;
            case "teal" -> 0x28C8B8;
            case "blue" -> 0x2B62F0;
            case "violet" -> 0x8B3FE0;
            case "purple" -> 0x6A1FB0;
            case "pink" -> 0xF060C0;
            case "white" -> 0xF0F0FF;
            case "black" -> 0x241830;
            default -> -2; // unrecognised
        };
    }

    /** Low/Mid/High within the current rank. Ignored at Academy, which has no grades. */
    private static int parseTier(String tier) {
        return switch (tier.toLowerCase(Locale.ROOT)) {
            case "low" -> 0;
            case "mid" -> 1;
            case "high" -> 2;
            default -> -1;
        };
    }

    private static String parseClan(String clan) {
        return switch (clan.toLowerCase(Locale.ROOT)) {
            case "uzumaki", "uchiha", "hyuga", "nara", "haruno", "senju",
                 "akimichi", "yamanaka", "inuzuka", "aburame" -> clan.toLowerCase(Locale.ROOT);
            case "none" -> "";
            default -> null;
        };
    }

    private static String parseNature(String nature) {
        return switch (nature.toLowerCase(Locale.ROOT)) {
            case "fire", "water", "wind", "earth", "lightning" -> nature.toLowerCase(Locale.ROOT);
            case "none" -> "";
            default -> null;
        };
    }
}
