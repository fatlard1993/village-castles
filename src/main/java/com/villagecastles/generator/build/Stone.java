package com.villagecastles.generator.build;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/** One material in the shapes a mason cuts it to. */
public record Stone(Block full, Block stairs, Block half) {

    public BlockState block() {
        return full.defaultBlockState();
    }

    /** A step climbing the way it faces. */
    public BlockState step(Direction climbs) {
        return stairs.defaultBlockState().setValue(StairBlock.FACING, climbs);
    }

    /** The same step hung upside down: its back to the wall it faces, tucked under whatever it carries. */
    public BlockState corbel(Direction toWall) {
        return step(toWall).setValue(StairBlock.HALF, Half.TOP);
    }

    public BlockState slab() {
        return half.defaultBlockState();
    }

    public BlockState shelf() {
        return slab().setValue(SlabBlock.TYPE, SlabType.TOP);
    }
}
