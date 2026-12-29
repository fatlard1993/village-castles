package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.Condition;
import com.villagecastles.generator.ancient.HeightSampler;
import com.villagecastles.generator.ancient.Landform;
import com.villagecastles.generator.ancient.LandformSurvey;
import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.gametest.BeforeAfter.View;
import com.villagecastles.worldgen.AncientCastlePiece;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * An island castle in open sea: the survey names the island, the castle goes up chunk by chunk as it does while a
 * world generates, and a swimmer gets ashore and to its chests. The island is made here, since one the survey
 * takes is too rare to go looking for, and the sea round it is the world's own.
 */
public final class IslandCastle implements FabricClientGameTest {
	/** As far out as the survey looks, and a little more. */
	private static final int SEA = 48;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!ServerSmoke.full()) return;
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creation -> {
			creation.setSeed("10");
			creation.setGenerateStructures(false);
			creation.setAllowCommands(true);
			creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			Pictures.stage(context, world.getServer(), 3500);
			BlockPos[] sea = new BlockPos[1];
			world.getServer().runOnServer(s -> sea[0] = openSea(s.overworld()));
			Pictures.look(world.getServer(), Vec3.atCenterOf(sea[0].above(40)), Vec3.atCenterOf(sea[0]));
			Pictures.settle(context, world.getConnection());
			LandformSurvey.Site[] found = new LandformSurvey.Site[1];
			world.getServer().runOnServer(s -> {
				ServerLevel level = s.overworld();
				heap(level, sea[0]);
				var survey = LandformSurvey.survey(HeightSampler.live(level), sea[0].getX(), sea[0].getZ(), RandomSource.create(7));
				found[0] = survey.site().filter(site -> site.landform() == Landform.ISLAND)
					.orElseThrow(() -> new AssertionError("the survey does not call an island in open sea an island: " + survey));
			});
			LandformSurvey.Site site = found[0];
			for (Condition condition : Condition.values()) {
				Plan[] plan = new Plan[1];
				Map<BlockPos, BlockState> before = new LinkedHashMap<>();
				world.getServer().runOnServer(s -> plan[0] = raise(s.overworld(), site, condition, before));
				// What is wired, wet or falling has its say before anybody walks in.
				context.waitTicks(40);
				if (condition == Condition.WEATHERED) picture(context, world, site);
				world.getServer().runOnServer(s -> visit(s.overworld(), site.anchor(), condition.id(), plan[0]));
				world.getServer().runOnServer(s -> {
					for (BlockPos pos : before.keySet()) if (s.overworld().getBlockEntity(pos) instanceof Container box) box.clearContent();
					before.forEach((pos, state) -> s.overworld().setBlock(pos, state, 2 | 16));
				});
			}
		}
		context.waitTicks(10);
	}

	/** Water too deep to stand in as far as the survey looks, asked of the generator, which need build none of it. */
	private static BlockPos openSea(ServerLevel level) {
		HeightSampler land = HeightSampler.worldgen(level.getChunkSource().getGenerator(), level, level.getChunkSource().randomState());
		for (int out = 0; out <= 6400; out += 128) for (int x = -out; x <= out; x += 128) {
			for (int z = -out; z <= out; z += Math.abs(x) == out ? 128 : Math.max(2 * out, 1)) {
				// Icebergs stand in a frozen sea and the generator's heights leave them out.
				boolean frozen = level.getBiome(new BlockPos(x, level.getSeaLevel(), z)).unwrapKey().orElseThrow().identifier().getPath().contains("frozen");
				if (!frozen && open(land, x, z)) return new BlockPos(x, level.getSeaLevel(), z);
			}
		}
		throw new AssertionError("no open sea within reach to stand an island in");
	}

	private static boolean open(HeightSampler land, int x, int z) {
		for (int dx = -SEA; dx <= SEA; dx += 8) for (int dz = -SEA; dz <= SEA; dz += 8) {
			if (land.surface(x + dx, z + dz) - land.floor(x + dx, z + dz) < 8) return false;
		}
		return true;
	}

	/** An island some forty blocks across, eight high in the middle, shelving into the sea. */
	private static void heap(ServerLevel level, BlockPos sea) {
		HeightSampler land = HeightSampler.live(level);
		for (int dx = -30; dx <= 30; dx++) for (int dz = -30; dz <= 30; dz++) {
			double out = Math.pow(Math.pow(dx, 4) + Math.pow(dz, 4), 0.25);
			long top = Math.round(sea.getY() + (out <= 22 ? 8 * (1 - out * out / 529) : 0.7 - 3.5 * (out - 22)));
			int x = sea.getX() + dx, z = sea.getZ() + dz;
			for (int y = land.floor(x, z); y <= top; y++) {
				boolean beach = top <= sea.getY() + 1;
				level.setBlock(new BlockPos(x, y, z), (y < top - 3 ? Blocks.STONE : beach ? Blocks.SAND : y == top ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
			}
		}
	}

	private static Plan raise(ServerLevel level, LandformSurvey.Site site, Condition condition, Map<BlockPos, BlockState> before) {
		var piece = new AncientCastlePiece(site, condition, "temperate", LandformSurvey.sampleField(HeightSampler.live(level), site), 7);
		Plan plan = piece.draw();
		for (BlockPos pos : plan.blocks().keySet()) before.put(pos, level.getBlockState(pos));
		for (Plan.Chest chest : plan.chests()) for (BlockPos pos : List.of(chest.pos(), chest.pos().above())) before.putIfAbsent(pos, level.getBlockState(pos));
		for (Plan.Spawner spawner : plan.spawners()) before.putIfAbsent(spawner.pos(), level.getBlockState(spawner.pos()));
		for (Plan.Dig dig : plan.digs()) before.putIfAbsent(dig.pos(), level.getBlockState(dig.pos()));
		BoundingBox box = piece.getBoundingBox();
		for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
			var chunk = new BoundingBox(x << 4, level.getMinY(), z << 4, (x << 4) + 15, level.getMaxY(), (z << 4) + 15);
			piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), chunk, new ChunkPos(x, z), site.anchor());
		}
		return plan;
	}

	private static void visit(ServerLevel level, BlockPos at, String condition, Plan plan) {
		if (plan.chests().isEmpty()) throw new AssertionError("the " + condition + " island castle has no chest");
		List<BlockPos> water = new ArrayList<>();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos start = at.relative(side, 40).atY(level.getSeaLevel() - 1);
			if (level.getFluidState(start).isEmpty()) throw new AssertionError("no sea to swim in from at " + start.toShortString());
			water.add(start);
		}
		Supplier<Walk> ashore = () -> Walk.through(level, at, 44, water);
		Walk walk = ashore.get();
		for (Plan.Chest chest : plan.chests()) {
			BlockPos pos = chest.pos();
			String where = "the " + condition + " island castle's chest at " + pos.toShortString();
			if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity box)) throw new AssertionError(where + " is " + level.getBlockState(pos));
			if (box.getLootTable() == null) throw new AssertionError(where + " has nothing to find in it");
			if (ChestBlock.isChestBlockedAt(level, pos)) throw new AssertionError(where + " cannot be opened");
			if (!walk.beside(pos)) throw new AssertionError("nobody can walk to " + where);
		}
		System.out.println("[IslandCastle] " + condition + ": ashore and at " + plan.chests().size() + " chests");
		Walk.stopsAtWalls(level, plan.chests().getFirst().pos(), ashore);
	}

	/** Taken on every full run, not only one for pictures, and kept with that run. */
	private static void picture(ClientGameTestContext context, TestSingleplayerContext world, LandformSurvey.Site site) {
		Vec3 o = Vec3.atBottomCenterOf(site.anchor());
		Pictures.look(world.getServer(), o.add(new Vec3(36, 34, 48).yRot((float) Math.toRadians(-site.facing().toYRot()))), o.add(0, 8, 0));
		Pictures.frame(context, world.getConnection(), "island-weathered-new-air");
		BeforeAfter.shoot(context, world, site.anchor(), "island-weathered-new", site.facing().getOpposite(), new View("back", 36, 34, 48, 0, 8, 0));
	}
}
