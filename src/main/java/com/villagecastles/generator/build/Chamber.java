package com.villagecastles.generator.build;

import com.villagecastles.generator.build.Lock.Seat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What stands between a visitor and the best chest. One is chosen for each castle from its seed; each is solved with
 * what is in the castle or on a traveller, and each says how where it can be seen.
 */
public enum Chamber {
    /** Four levers, four pillars: throw the levers whose pillar has a light by it, and leave the rest. */
    PILLARS {
        @Override void set(Lock lock, boolean[] answer) {
            for (int i = 0; i < 4; i++) {
                Seat seat = Lock.SEATS[i];
                lever(lock, seat, answer[i]);
                light(lock, seat, answer[i]);
            }
        }
    },
    /** Four plates, four pillars: lay something on the plates whose pillar has a light by it. */
    OFFERINGS {
        @Override void set(Lock lock, boolean[] answer) {
            for (int i = 0; i < 4; i++) {
                Seat seat = Lock.SEATS[i];
                Direction outward = lock.outward(seat.side());
                lock.set(3 * seat.side(), 0, seat.b(), Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                lock.set(3 * seat.side(), 1, seat.b(), Blocks.DARK_OAK_PRESSURE_PLATE.defaultBlockState());
                lock.wrongWhenLit(seat);
                if (answer[i]) {
                    // The torch on the plate's stone lights the plinth stone over it until something weighs the plate down.
                    lock.set(2 * seat.side(), 0, seat.b(), Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, outward.getOpposite()).setValue(RedstoneWallTorchBlock.LIT, true));
                } else {
                    lock.set(2 * seat.side(), 0, seat.b(), Blocks.REPEATER.defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, outward).setValue(DiodeBlock.POWERED, false));
                }
                light(lock, seat, answer[i]);
            }
        }
    },
    /** Four lamps with a target over each: a hit puts a lamp out, or lights it again. The door wants the dark. */
    EYES {
        @Override void set(Lock lock, boolean[] answer) {
            lock.lightBehind();
            BlockState lamp = Blocks.COPPER_BULB.waxed().weathered().defaultBlockState().setValue(CopperBulbBlock.LIT, true);
            for (Seat seat : Lock.SEATS) {
                lock.wrongWhenFull(seat, lamp);
                lock.set(2 * seat.side(), 2, seat.b(), Blocks.TARGET.defaultBlockState());
            }
        }
    },
    /** Four levers under four stones; the same four stones are down the crypt, some with a candle burning. */
    STONES {
        @Override void set(Lock lock, boolean[] answer) {
            lock.lightBehind();
            for (int i = 0; i < 4; i++) {
                Seat seat = Lock.SEATS[i];
                lever(lock, seat, answer[i]);
                lock.set(2 * seat.side(), 2, seat.b(), STONE[i].defaultBlockState());
                lock.set(2 * seat.side(), 3, seat.b(), STONE[i].defaultBlockState());
            }
        }

        @Override void clue(Mason mason, BlockPos mouth, Direction into, boolean[] answer) {
            Direction across = into.getClockWise();
            for (int i = 0; i < 4; i++) {
                int side = i % 2 == 0 ? -1 : 1;
                BlockPos niche = mouth.relative(into, 6 + i / 2 * 2).relative(across, side * 2), back = niche.relative(across, side);
                mason.plan.set(niche, STONE[i].defaultBlockState());
                mason.plan.set(niche.above(), Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, answer[i]));
                for (int up = 0; up <= 2; up++) mason.plan.set((up < 2 ? back : niche).above(up), mason.voice.dressed());
            }
        }
    };

    /** Four stones nobody could take for one another, or for the castle's own. */
    private static final Block[] STONE = {Blocks.CALCITE, Blocks.CUT_COPPER.waxed().unaffected(), Blocks.AMETHYST_BLOCK, Blocks.MUD_BRICKS};

    /** Draws the puzzle into a lock already raised. {@code answer} is which seats want doing; never none, never all. */
    abstract void set(Lock lock, boolean[] answer);

    /** Whatever of the puzzle is told down the crypt, once the crypt is dug. */
    void clue(Mason mason, BlockPos mouth, Direction into, boolean[] answer) {}

    /** One for this castle. A castle with no crypt has nowhere to tell the last of them. */
    static Chamber choose(RandomSource random, boolean crypt) {
        return values()[random.nextInt(crypt ? 4 : 3)];
    }

    /** One, two or three of the four, so neither leaving everything nor doing everything opens the door. */
    static boolean[] answer(RandomSource random) {
        int bits = 1 + random.nextInt(14);
        return new boolean[] {(bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0, (bits & 8) != 0};
    }

    private static void lever(Lock lock, Seat seat, boolean thrown) {
        lock.set(3 * seat.side(), 1, seat.b(), Blocks.LEVER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, lock.outward(seat.side())));
        if (thrown) lock.wrongWhenDark(seat);
        else lock.wrongWhenLit(seat);
    }

    /** By the pillar nearest a seat, on the side toward the plinth. */
    private static void light(Lock lock, Seat seat, boolean lit) {
        int[] pillar = seat.pillar();
        lock.set(pillar[0], 1, pillar[1] - Integer.signum(pillar[1]), lit ? lock.mason.voice.lantern() : Mason.AIR);
    }
}
