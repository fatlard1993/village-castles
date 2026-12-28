package com.villagecastles.generator.build;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.RedstoneSide;

/**
 * A strongroom on a plinth behind an iron door, and the works under its floor that hold the door shut. Whatever the
 * puzzle, it comes to four signals through the plinth's sides, and any one of them that is wrong lights the wire; the
 * door opens when nothing does. So a new puzzle is only a new way of being wrong, and the works are drawn once.
 *
 * <p>Cells are counted from the middle: {@code a} to the right of somebody looking in at the door, {@code b} away
 * from them, {@code h} up from the floor the plinth stands on.
 */
final class Lock {

    /** One of the four places a puzzle reaches the works: a side of the plinth, and which of its two cells. */
    record Seat(int side, int b) {
        /** The pillar of the undercroft that this seat is nearest. */
        int[] pillar() { return new int[] {side * 4, b == 0 ? -4 : 4}; }
    }

    static final Seat[] SEATS = {new Seat(-1, 0), new Seat(1, 0), new Seat(-1, 1), new Seat(1, 1)};

    final Mason mason;
    final int cx, cz, floor;
    /** Out of the door, and to the right of somebody walking in. */
    final Direction out, in, right;

    Lock(Mason mason, int cx, int cz, int floor, Direction out) {
        this.mason = mason;
        this.cx = cx;
        this.cz = cz;
        this.floor = floor;
        this.out = out;
        this.in = out.getOpposite();
        this.right = in.getClockWise();
    }

    BlockPos at(int a, int h, int b) {
        return new BlockPos(cx + right.getStepX() * a + in.getStepX() * b, floor + h, cz + right.getStepZ() * a + in.getStepZ() * b);
    }

    void set(int a, int h, int b, BlockState state) {
        BlockPos pos = at(a, h, b);
        mason.set(pos.getX(), pos.getY(), pos.getZ(), state);
        mason.kept.add(pos);
    }

    Direction outward(int side) { return side > 0 ? right : right.getOpposite(); }

    /** The room, its door and steps, and the works with every seat still blank stone. */
    void raise(int storey) {
        Voice v = mason.voice;
        BlockState trim = v.trimStone().block();
        for (int a = -2; a <= 2; a++) for (int b = -3; b <= 2; b++) {
            if (b == -3 && Math.abs(a) == 2) continue;
            for (int h = 0; h < storey; h++) set(a, h, b, h == 0 || h == 2 || h == 6 ? trim : v.dressed());
        }
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int h = 3; h <= 5; h++) set(a, h, b, Mason.AIR);
        for (int h = 3; h <= 4; h++) {
            set(0, h, -2, Mason.AIR);
            set(0, h, -3, Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, in)
                .setValue(DoorBlock.HALF, h == 3 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER));
        }
        // The door shuts behind whoever goes in; this is how they come out.
        set(0, 4, -2, Blocks.STONE_BUTTON.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, right.getOpposite()));
        for (int a = -1; a <= 1; a++) {
            set(a, 1, -4, trim);
            set(a, 2, -4, v.trimStone().step(in));
            set(a, 1, -5, v.trimStone().step(in));
            for (int h = 3; h <= 5; h++) set(a, h, -4, Mason.AIR);
            for (int h = 2; h <= 4; h++) set(a, h, -5, Mason.AIR);
        }
        for (int a = -2; a <= 2; a += 4) {
            set(a, 1, -4, v.monolith());
            set(a, 2, -4, v.lantern());
        }
        set(1, 3, 1, v.lantern());
        set(-1, 3, 1, v.lantern());

        // The wire runs back from a repeater under the threshold; the torch it puts out stands under the door.
        for (int b = 0; b <= 1; b++) set(0, 1, b, wire());
        set(0, 1, -1, Blocks.REPEATER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, in).setValue(DiodeBlock.POWERED, true));
        set(0, 1, -3, Blocks.REDSTONE_WALL_TORCH.defaultBlockState().setValue(RedstoneWallTorchBlock.FACING, out).setValue(RedstoneWallTorchBlock.LIT, false));
    }

    /** Lights behind the plinth, for a puzzle that does not count lights. */
    void lightBehind() {
        for (int a = -2; a <= 2; a += 4) set(a, 1, 3, mason.voice.lantern());
    }

    /** Wrong while its plinth stone has a signal: the wire runs to the stone's back and takes it. */
    void wrongWhenLit(Seat seat) {
        set(seat.side, 1, seat.b, wire());
    }

    /** Wrong while its plinth stone has none: a torch on the stone's back, out when the signal comes. */
    void wrongWhenDark(Seat seat) {
        set(seat.side, 1, seat.b, Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
            .setValue(RedstoneWallTorchBlock.FACING, outward(-seat.side)).setValue(RedstoneWallTorchBlock.LIT, true));
    }

    /** Wrong while the block in the plinth's side reads as anything at all. */
    void wrongWhenFull(Seat seat, BlockState read) {
        set(2 * seat.side, 1, seat.b, read);
        set(seat.side, 1, seat.b, Blocks.COMPARATOR.defaultBlockState()
            .setValue(HorizontalDirectionalBlock.FACING, outward(seat.side)).setValue(DiodeBlock.POWERED, true));
    }

    /** Wire as it lies when something wrong is feeding it, joined all round: every neighbour it has is one it serves. */
    private static BlockState wire() {
        BlockState wire = Blocks.REDSTONE_WIRE.defaultBlockState().setValue(RedstoneWireBlock.POWER, 14);
        for (Direction side : Direction.Plane.HORIZONTAL) wire = wire.setValue(RedstoneWireBlock.PROPERTY_BY_DIRECTION.get(side), RedstoneSide.SIDE);
        return wire;
    }
}
