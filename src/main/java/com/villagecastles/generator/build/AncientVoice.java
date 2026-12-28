package com.villagecastles.generator.build;

import com.villagecastles.generator.ancient.AncientPalette;
import com.villagecastles.generator.ancient.Condition;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The ancients: a body of deepslate over a rougher foot, every line of it drawn in the region's own lighter
 * stone, under roofs of copper long since gone green. The dark is only as dark as the pale beside it.
 */
public final class AncientVoice implements Voice {

    private static final Stone DEEPSLATE = new Stone(Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICK_SLAB);
    private static final Stone ROUGH = new Stone(Blocks.COBBLED_DEEPSLATE, Blocks.COBBLED_DEEPSLATE_STAIRS, Blocks.COBBLED_DEEPSLATE_SLAB);
    private static final Stone TILES = new Stone(Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB);
    private static final Stone COPPER = new Stone(
        Blocks.CUT_COPPER.waxed().oxidized(), Blocks.CUT_COPPER_STAIRS.waxed().oxidized(), Blocks.CUT_COPPER_SLAB.waxed().oxidized());

    private final AncientPalette old;
    private final Stone trim;
    /** How far the two stones run into each other: close greys may mottle, a pale stone on a black one needs a cleaner line. */
    private final double ragged;

    public AncientVoice(AncientPalette old) {
        this.old = old;
        this.ragged = switch (old.tint.id()) { case "desert", "savanna", "snowy" -> 0.35; default -> 0.9; };
        this.trim = switch (old.tint.id()) {
            case "desert" -> new Stone(Blocks.CUT_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB);
            case "savanna" -> new Stone(Blocks.MUD_BRICKS, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB);
            case "taiga" -> new Stone(Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB);
            case "snowy" -> new Stone(Blocks.POLISHED_CALCITE_BRICKS, Blocks.POLISHED_CALCITE_BRICK_STAIRS, Blocks.POLISHED_CALCITE_BRICK_SLAB);
            default -> new Stone(Blocks.TUFF_BRICKS, Blocks.TUFF_BRICK_STAIRS, Blocks.TUFF_BRICK_SLAB);
        };
    }

    public AncientPalette palette() {
        return old;
    }

    @Override
    public BlockState wall(int x, int y, int z, double up) {
        double age = blotch(x, y, z, 4, 1);
        // The foot's rough stone climbs into the wall in tongues rather than stopping at a line.
        if (up + (age - 0.5) * 0.45 < 0.14) return foot(x, y, z);
        double worn = switch (condition()) { case PRISTINE -> 0; case WEATHERED -> 0.22; case CRUMBLING -> 0.3; case RUINED -> 0.36; };
        if (age < worn) return (unit(x, y, z, 2) < 0.6 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
        // Higher up the region's own stone takes over from the deep stone, course by course and in patches.
        double rise = (up - 0.42) * 1.25;
        if (rise - ragged * 0.5 - 0.06 > 0.34) return trim.block();
        double pale = rise + ragged * 0.5 + 0.06 <= 0.34 ? 0 : rise + (blotch(x, y, z, 5, 7) - 0.5) * ragged + (unit(x, y, z, 8) - 0.5) * 0.12;
        if (pale > 0.34) return trim.block();
        if (age > 0.72) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    }

    @Override
    public BlockState foot(int x, int y, int z) {
        return (blotch(x, y, z, 3, 3) < 0.45 ? Blocks.BLACKSTONE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
    }

    @Override public Stone footStone() { return ROUGH; }
    @Override public Stone trimStone() { return trim; }
    @Override public Stone crownStone() { return trim; }
    @Override public Stone roofStone() { return COPPER; }
    @Override public Stone slateStone() { return TILES; }
    @Override public BlockState pane() { return Blocks.IRON_BARS.defaultBlockState(); }

    @Override
    public BlockState yard(int x, int z) {
        double wear = blotch(x, 0, z, 6, 5);
        Block block = switch (old.tint.id()) {
            case "desert" -> wear < 0.5 ? Blocks.SMOOTH_SANDSTONE : Blocks.SAND;
            case "savanna" -> wear < 0.45 ? Blocks.PACKED_MUD : wear < 0.6 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
            case "snowy" -> wear < 0.45 ? Blocks.COBBLED_DEEPSLATE : Blocks.GRASS_BLOCK;
            default -> wear < 0.35 ? Blocks.MOSS_BLOCK : wear < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK;
        };
        return block.defaultBlockState();
    }

    @Override
    public BlockState path(int x, int z) {
        double wear = unit(x, 0, z, 6);
        if (wear < 0.55) return trim.block();
        return (wear < 0.8 ? Blocks.POLISHED_DEEPSLATE : Blocks.COBBLED_DEEPSLATE).defaultBlockState();
    }

    @Override public BlockState masonryAt(int x, int y, int z) { return wall(x, y, z, 0.5); }
    @Override public BlockState trimAt(int x, int y, int z) { return trim.block(); }
    @Override public BlockState floorAt(int x, int y, int z) { return old.floorAt(x, y, z); }
    @Override public BlockState plinth() { return old.plinth(); }
    @Override public BlockState monolith() { return old.monolith(); }
    @Override public BlockState dressed() { return old.dressed(); }
    @Override public BlockState roof() { return COPPER.block(); }
    @Override public BlockState roofStairs() { return COPPER.stairs().defaultBlockState(); }
    @Override public BlockState roofSlab() { return COPPER.slab(); }
    @Override public BlockState parapet() { return old.parapet(); }
    @Override public BlockState lantern() { return old.lantern(); }
    @Override public BlockState stairs() { return old.stairs(); }
    @Override public BlockState slab() { return old.slab(); }
    @Override public BlockState rubble(RandomSource random) { return old.rubble(random); }
    @Override public BlockState beam() { return old.beam(); }
    @Override public Condition condition() { return old.condition(); }
    @Override public long seed() { return old.seed(); }
}
