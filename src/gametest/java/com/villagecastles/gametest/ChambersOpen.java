package com.villagecastles.gametest;

import com.villagecastles.generator.Drawing;
import com.villagecastles.generator.ancient.AncientCastleDesigner;
import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.worldgen.AncientCastlePiece;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Every puzzle before the best chest, worked by hand in a castle placed the way the world places one: shut when found,
 * shut on every wrong answer, open on the one its clue gives and on no other, and never a trap for whoever is inside.
 */
public final class ChambersOpen implements FabricClientGameTest {
	private enum Kind { PILLARS, OFFERINGS, EYES, STONES }

	/** The strongroom as found: its door, and the ways the puzzle is laid out from it. */
	private record Found(Kind kind, BlockPos door, Direction in, Plan plan) {
		BlockPos at(int a, int h, int b) {
			return door.below(3).relative(in, 3 + b).relative(in.getClockWise(), a).above(h);
		}
		BlockPos seat(int i, int out, int h) { return at((i % 2 == 0 ? -1 : 1) * out, h, i / 2); }
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			if (Pictures.wanted()) Pictures.stage(context, world.getServer(), Pictures.MORNING);
			for (Kind kind : Kind.values()) {
				Found found = find(kind);
				world.getServer().runOnServer(s -> {
					ServerLevel level = s.overworld();
					s.getPlayerList().getPlayers().getFirst().setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
					s.getPlayerList().getPlayers().getFirst().teleportTo(found.door.getX(), found.door.getY() + 30, found.door.getZ());
					for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) level.getChunk(x, z);
					AncientCastlePiece.place(level, found.plan, new BoundingBox(-90, level.getMinY(), -90, 90, level.getMaxY(), 90), 7, level.getRandom());
				});
				context.waitTicks(60);
				if (open(world, found)) throw new AssertionError(kind + " is open before anybody touches it");
				if (Pictures.wanted()) {
					Pictures.look(world.getServer(), Vec3.atBottomCenterOf(found.at(-5, 1, -3)), Vec3.atBottomCenterOf(found.at(-1, 1, 1)));
					Pictures.shoot(context, world.getConnection(), "chamber-" + kind.name().toLowerCase(java.util.Locale.ROOT));
				}
				if (kind == Kind.EYES) eyes(context, world, found);
				else answers(context, world, found);
				inside(context, world, found);
				world.getServer().runOnServer(s -> {
					for (BlockPos pos : found.plan.blocks().keySet()) s.overworld().setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16 | 32);
					s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(found.door).inflate(60)).forEach(ItemEntity::discard);
				});
				context.waitTicks(5);
			}
		}
		context.waitTicks(10);
	}

	/** Every way to leave the four but as they were found, one thing changed at a time as a player would. */
	private static void answers(ClientGameTestContext context, TestSingleplayerContext world, Found found) {
		List<Integer> opened = new ArrayList<>();
		int now = 0;
		for (int step = 1; step <= 15; step++) {
			int next = (step ^ step >> 1) & 15;
			for (int i = 0; i < 4; i++) {
				boolean on = (next >> i & 1) != 0;
				if (on == ((now >> i & 1) != 0)) continue;
				BlockPos at = found.seat(i, 3, 1);
				world.getServer().runOnServer(s -> work(s.overworld(), found.kind, at, on));
			}
			now = next;
			context.waitTicks(found.kind == Kind.OFFERINGS ? 50 : 15);
			if (open(world, found)) opened.add(now);
		}
		int[] told = new int[1];
		world.getServer().runOnServer(s -> {
			for (int i = 0; i < 4; i++) if (told(s.overworld(), found, i)) told[0] |= 1 << i;
		});
		if (!opened.equals(List.of(told[0]))) throw new AssertionError(found.kind + " opens for " + opened + " and its clue says " + told[0]);
		// Left solved, for the visit inside.
		for (int i = 0; i < 4; i++) {
			BlockPos at = found.seat(i, 3, 1);
			boolean on = (told[0] >> i & 1) != 0;
			world.getServer().runOnServer(s -> work(s.overworld(), found.kind, at, on));
		}
		context.waitTicks(50);
		if (!open(world, found)) throw new AssertionError(found.kind + " does not open a second time");
		int first = Integer.numberOfTrailingZeros(told[0]);
		world.getServer().runOnServer(s -> work(s.overworld(), found.kind, found.seat(first, 3, 1), false));
		context.waitTicks(50);
	}

	private static void work(ServerLevel level, Kind kind, BlockPos at, boolean on) {
		BlockState state = level.getBlockState(at);
		if (kind == Kind.OFFERINGS) {
			if (!state.is(BlockTags.PRESSURE_PLATES)) throw new AssertionError("no plate at " + at.toShortString() + " but " + state);
			if (on) {
				ItemEntity laid = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, new ItemStack(Items.COBBLESTONE), 0, 0, 0);
				level.addFreshEntity(laid);
			} else level.getEntitiesOfClass(ItemEntity.class, new AABB(at)).forEach(ItemEntity::discard);
			return;
		}
		if (!state.is(Blocks.LEVER)) throw new AssertionError("no lever at " + at.toShortString() + " but " + state);
		if (state.getValue(LeverBlock.POWERED) != on) ((LeverBlock) state.getBlock()).pull(state, level, at, null);
	}

	/** What a player would read off the undercroft, or the crypt. */
	private static boolean told(ServerLevel level, Found found, int i) {
		if (found.kind != Kind.STONES) return level.getBlockState(found.at(i % 2 == 0 ? -4 : 4, 1, i / 2 == 0 ? -3 : 3)).is(Blocks.SOUL_LANTERN);
		Block stone = level.getBlockState(found.seat(i, 2, 2)).getBlock();
		Boolean lit = null;
		for (var entry : found.plan.blocks().entrySet()) {
			if (!entry.getValue().is(Blocks.CANDLE) || !level.getBlockState(entry.getKey().below()).is(stone)) continue;
			if (lit != null) throw new AssertionError("two candles on " + stone);
			BlockState candle = level.getBlockState(entry.getKey());
			lit = candle.is(Blocks.CANDLE) && candle.getValue(CandleBlock.LIT);
		}
		if (lit == null) throw new AssertionError("no candle anywhere on " + stone);
		return lit;
	}

	/** An arrow at each target; the door opens with the last lamp out and not before, and any one lamp lit again shuts it. */
	private static void eyes(ClientGameTestContext context, TestSingleplayerContext world, Found found) {
		for (int i = 0; i < 4; i++) {
			int seat = i;
			if (shoot(context, world, found, seat) && i < 3) throw new AssertionError("EYES open, if only for a moment, with " + (3 - i) + " lamps lit");
			boolean[] lit = new boolean[1];
			world.getServer().runOnServer(s -> lit[0] = s.overworld().getBlockState(found.seat(seat, 2, 1)).getValue(CopperBulbBlock.LIT));
			if (lit[0]) throw new AssertionError("an arrow in the target left its lamp lit");
		}
		if (!open(world, found)) throw new AssertionError("EYES stay shut with every lamp out");
		for (int i = 0; i < 4; i++) {
			shoot(context, world, found, i);
			if (open(world, found)) throw new AssertionError("EYES stay open with lamp " + i + " lit again");
			if (i == 3) break;
			shoot(context, world, found, i);
			if (!open(world, found)) throw new AssertionError("EYES stay shut with lamp " + i + " out again");
		}
	}

	/** @return whether the door stood open at any tick after the arrow flew */
	private static boolean shoot(ClientGameTestContext context, TestSingleplayerContext world, Found found, int seat) {
		world.getServer().runOnServer(s -> {
			Vec3 target = Vec3.atCenterOf(found.seat(seat, 2, 2)), from = Vec3.atCenterOf(found.seat(seat, 5, 2));
			Arrow arrow = new Arrow(s.overworld(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
			Vec3 way = target.subtract(from);
			arrow.shoot(way.x, way.y, way.z, 2, 0);
			s.overworld().addFreshEntity(arrow);
		});
		boolean opened = false;
		for (int tick = 0; tick < 40; tick++) {
			context.waitTicks(1);
			opened |= open(world, found);
		}
		return opened;
	}

	/** Shut in with the chest, the button by the door lets them out. */
	private static void inside(ClientGameTestContext context, TestSingleplayerContext world, Found found) {
		if (open(world, found)) throw new AssertionError(found.kind + " should be shut again by now");
		world.getServer().runOnServer(s -> {
			ServerLevel level = s.overworld();
			if (!level.getBlockState(found.at(0, 3, 1)).is(Blocks.CHEST)) throw new AssertionError("no chest inside " + found.kind);
			BlockPos at = found.at(0, 4, -2);
			BlockState button = level.getBlockState(at);
			((ButtonBlock) button.getBlock()).press(button, level, at, null);
		});
		context.waitTicks(4);
		if (!open(world, found)) throw new AssertionError(found.kind + " shuts a player in: the button inside does nothing");
		context.waitTicks(40);
		if (open(world, found)) throw new AssertionError(found.kind + " is left open by the button inside");
	}

	private static boolean open(TestSingleplayerContext world, Found found) {
		boolean[] open = new boolean[1];
		world.getServer().runOnServer(s -> {
			BlockState low = s.overworld().getBlockState(found.door), high = s.overworld().getBlockState(found.door.above());
			if (!low.is(Blocks.IRON_DOOR) || !high.is(Blocks.IRON_DOOR)) throw new AssertionError("no iron door at " + found.door.toShortString());
			open[0] = low.getValue(DoorBlock.OPEN) && high.getValue(DoorBlock.OPEN);
		});
		return open[0];
	}

	/** The first castle that drew this puzzle, ruins and all. */
	private static Found find(Kind kind) {
		for (long seed = 1; seed < 60; seed++) {
			var site = new LandformSurvey.Site(Landform.PLATEAU, new BlockPos(0, 70, 0), Landform.PLATEAU.radius, Direction.from2DDataValue((int) seed % 4));
			Plan plan = AncientCastleDesigner.draw(site, Condition.values()[(int) seed % 3], PartlyMade.land(), "temperate", seed, Drawing.SECOND);
			Function<java.util.function.Predicate<BlockState>, Boolean> any = test -> plan.blocks().values().stream().anyMatch(test);
			Kind drew = any.apply(b -> b.is(Blocks.TARGET)) ? Kind.EYES : any.apply(b -> b.is(BlockTags.PRESSURE_PLATES)) ? Kind.OFFERINGS
				: any.apply(b -> b.is(Blocks.CANDLE)) ? Kind.STONES : Kind.PILLARS;
			if (drew != kind) continue;
			for (var entry : plan.blocks().entrySet()) {
				BlockState state = entry.getValue();
				if (state.is(Blocks.IRON_DOOR) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) return new Found(kind, entry.getKey(), state.getValue(DoorBlock.FACING), plan);
			}
		}
		throw new AssertionError("no castle in sixty draws " + kind);
	}
}
