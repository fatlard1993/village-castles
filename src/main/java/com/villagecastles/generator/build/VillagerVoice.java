package com.villagecastles.generator.build;

import com.villagecastles.generator.BiomePalette;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.villager.VillagerPalette;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The villagers: the ancients' lines in whatever the village builds its houses from. Stone below, timber
 * above, glass in the windows and a pitched roof over everything that has a bed under it.
 */
public final class VillagerVoice implements Voice {

    private final VillagerPalette old;
    private final BiomePalette biome;
    private final Stone foot, trim, crown, roof, slate;
    private final Block body, bodyWorn, upper;
    private final DyeColor colour;

    public VillagerVoice(VillagerPalette old) {
        this.old = old;
        this.biome = old.biome();
        Stone cobble = new Stone(Blocks.COBBLESTONE, Blocks.COBBLESTONE_STAIRS, Blocks.COBBLESTONE_SLAB);
        Stone brick = new Stone(Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB);
        Stone dark = new Stone(Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB);
        Stone brickRoof = new Stone(Blocks.BRICKS, Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB);
        Stone wood = new Stone(biome.planks, biome.woodStairs, biome.woodSlab);
        switch (biome) {
            case DESERT -> {
                foot = new Stone(Blocks.SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.SANDSTONE_SLAB);
                trim = new Stone(Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB);
                crown = new Stone(Blocks.CUT_SANDSTONE, Blocks.SANDSTONE_STAIRS, Blocks.CUT_SANDSTONE_SLAB);
                roof = brickRoof; slate = wood;
                body = Blocks.CUT_SANDSTONE; bodyWorn = Blocks.SANDSTONE; upper = Blocks.TERRACOTTA;
                colour = DyeColor.CYAN;
            }
            case SAVANNA -> {
                foot = cobble;
                trim = new Stone(Blocks.PACKED_MUD, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB);
                crown = new Stone(Blocks.MUD_BRICKS, Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB);
                roof = wood; slate = wood;
                body = Blocks.MUD_BRICKS; bodyWorn = Blocks.PACKED_MUD; upper = Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE);
                colour = DyeColor.ORANGE;
            }
            case TAIGA -> {
                foot = new Stone(Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_SLAB);
                trim = brick;
                crown = cobble;
                roof = dark; slate = wood;
                body = Blocks.COBBLESTONE; bodyWorn = Blocks.MOSSY_COBBLESTONE; upper = biome.planks;
                colour = DyeColor.GREEN;
            }
            case SNOWY -> {
                foot = cobble;
                trim = new Stone(Blocks.POLISHED_DIORITE, Blocks.POLISHED_DIORITE_STAIRS, Blocks.POLISHED_DIORITE_SLAB);
                crown = brick;
                roof = dark; slate = wood;
                body = Blocks.STONE_BRICKS; bodyWorn = Blocks.STONE; upper = Blocks.CALCITE;
                colour = DyeColor.LIGHT_BLUE;
            }
            default -> {
                foot = cobble;
                trim = new Stone(Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_STAIRS, Blocks.POLISHED_ANDESITE_SLAB);
                crown = brick;
                roof = dark; slate = new Stone(Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB);
                body = Blocks.STONE_BRICKS; bodyWorn = Blocks.ANDESITE; upper = Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE);
                colour = DyeColor.RED;
            }
        }
    }

    public VillagerPalette palette() { return old; }
    public BiomePalette biome() { return biome; }
    public DyeColor colour() { return colour; }

    /** What fills a timber frame. */
    @Override
    public BlockState infill(int x, int y, int z) { return upper.defaultBlockState(); }

    @Override
    public BlockState wall(int x, int y, int z, double up) {
        double age = blotch(x, y, z, 4, 1);
        if (up + (age - 0.5) * 0.4 < 0.16) return foot(x, y, z);
        if (age < 0.42 && unit(x, y, z, 2) < 0.4) return bodyWorn.defaultBlockState();
        return body.defaultBlockState();
    }

    @Override public BlockState foot(int x, int y, int z) { return foot.block(); }
    @Override public Stone footStone() { return foot; }
    @Override public Stone trimStone() { return trim; }
    @Override public Stone crownStone() { return crown; }
    @Override public Stone roofStone() { return roof; }
    @Override public Stone slateStone() { return slate; }
    @Override public boolean timbered() { return true; }
    @Override public BlockState pane() { return Blocks.GLASS_PANE.defaultBlockState(); }

    @Override
    public BlockState yard(int x, int z) {
        double wear = blotch(x, 0, z, 6, 5);
        return switch (biome) {
            case DESERT -> (wear < 0.45 ? Blocks.SMOOTH_SANDSTONE : Blocks.SAND).defaultBlockState();
            case TAIGA -> (wear < 0.4 ? Blocks.PODZOL : wear < 0.5 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
            default -> (wear < 0.38 ? Blocks.DIRT_PATH : wear < 0.46 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState();
        };
    }

    @Override
    public BlockState path(int x, int z) {
        double wear = unit(x, 0, z, 6);
        return switch (biome) {
            case DESERT -> (wear < 0.6 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE).defaultBlockState();
            case SAVANNA -> (wear < 0.6 ? Blocks.PACKED_MUD : Blocks.DIRT_PATH).defaultBlockState();
            default -> (wear < 0.4 ? Blocks.COBBLESTONE : wear < 0.6 ? Blocks.ANDESITE : Blocks.GRAVEL).defaultBlockState();
        };
    }

    @Override
    public void standard(Mason mason, int x, int y, int z, net.minecraft.core.Direction out) {
        mason.set(x, y, z, Blocks.WALL_BANNER.pick(colour).defaultBlockState()
            .setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, out));
    }

    @Override public BlockState leaf() { return old.door(); }
    @Override public BlockState railing() { return old.fence(); }
    @Override public BlockState hearth() { return Blocks.CAMPFIRE.defaultBlockState(); }
    @Override public BlockState masonryAt(int x, int y, int z) { return wall(x, y, z, 0.5); }
    @Override public BlockState trimAt(int x, int y, int z) { return trim.block(); }
    @Override public BlockState floorAt(int x, int y, int z) { return old.planks(); }
    @Override public BlockState plinth() { return foot.block(); }
    @Override public BlockState monolith() { return trim.block(); }
    @Override public BlockState dressed() { return trim.block(); }
    @Override public BlockState roof() { return roof.block(); }
    @Override public BlockState roofStairs() { return roof.stairs().defaultBlockState(); }
    @Override public BlockState roofSlab() { return roof.slab(); }
    @Override public BlockState parapet() { return old.parapet(); }
    @Override public BlockState lantern() { return old.lantern(); }
    @Override public BlockState stairs() { return old.stairs(); }
    @Override public BlockState slab() { return old.slab(); }
    @Override public BlockState rubble(RandomSource random) { return foot.block(); }
    @Override public BlockState beam() { return old.beam(); }
    @Override public Condition condition() { return Condition.PRISTINE; }
    @Override public long seed() { return old.seed(); }
}
