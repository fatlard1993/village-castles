package com.villagecastles.command;

import com.mojang.brigadier.CommandDispatcher;
import com.villagecastles.VillageCastles;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.villager.VillagerCastleDesigner;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.stream.Collectors;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
/**
 * The {@code /village-castles} root. Every castle is generated, none is pasted:
 *
 * <pre>
 *   /village-castles ancient &lt;landform&gt; [condition] [seed]  - raise an ancient castle here
 *   /village-castles ancientscan                            - what landform the classifier sees here
 *   /village-castles villager &lt;size&gt; [biome] [seed]         - raise a villager castle here
 *   /village-castles list                                   - the vocabulary
 * </pre>
 */
public class GenerateCastleCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Every command here builds or reads at the player. 26.4's requires takes nothing but a
        // permission level, so each command refuses a source that is not a player itself.
        dispatcher.register(playersOnly(
            Commands.literal("village-castles")
                .then(AncientCastleCommands.ancient())
                .then(AncientCastleCommands.ancientScan())
                .then(AncientCastleCommands.villager())
                .then(Commands.literal("list").executes(ctx -> {
                    String landforms = Arrays.stream(Landform.values())
                        .map(Landform::id).collect(Collectors.joining(", "));
                    String conditions = Arrays.stream(Condition.values())
                        .filter(c -> c != Condition.PRISTINE)
                        .map(Condition::id).collect(Collectors.joining(", "));
                    String sizes = Arrays.stream(VillagerCastleDesigner.Size.values())
                        .map(VillagerCastleDesigner.Size::id).collect(Collectors.joining(", "));
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "Ancient landforms: " + landforms
                            + "\nAncient conditions: " + conditions
                            + "\nVillager sizes: " + sizes
                            + "\nVillager biomes: plains, desert, savanna, taiga, snowy"), false);
                    return 1;
                }))
                .then(Commands.literal("help").executes(ctx -> {
                    ctx.getSource().sendSuccess(() -> Component.literal(
                        "/village-castles ancient <landform> [condition] [seed]"
                            + "\n/village-castles ancientscan"
                            + "\n/village-castles villager <size> [biome] [seed]"
                            + "\n/village-castles list"), false);
                    return 1;
                }))
        ));

        VillageCastles.LOGGER.info("Registered /village-castles command");
    }

    private static LiteralArgumentBuilder<CommandSourceStack> playersOnly(LiteralArgumentBuilder<CommandSourceStack> root) {
        return (LiteralArgumentBuilder<CommandSourceStack>) gated(root.build());
    }

    /** This node and everything under it, each command refusing a source that is not a player. */
    private static ArgumentBuilder<CommandSourceStack, ?> gated(CommandNode<CommandSourceStack> node) {
        ArgumentBuilder<CommandSourceStack, ?> builder = node.createBuilder();
        Command<CommandSourceStack> command = node.getCommand();
        if (command != null) {
            builder.executes(context -> {
                if (!context.getSource().isPlayer()) {
                    context.getSource().sendFailure(Component.translatable("permissions.requires.player"));
                    return 0;
                }
                return command.run(context);
            });
        }
        for (CommandNode<CommandSourceStack> child : node.getChildren()) builder.then(gated(child));
        return builder;
    }
}
