package com.villagecastles.gametest;

import com.villagecastles.generator.villager.VillagerCastleDesigner;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Village Builder raises every castle it was given, by its own hand, on a plain: each stands with its chests and beds,
 * and a player walking up reaches all of them. Asked for by name, since that mod is not here to compile against.
 */
public final class BuilderCastles implements FabricClientGameTest {
	private static final String BUILDER = "justfatlard.village_builder.";
	private static final int ROUND = 16;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!ServerSmoke.full()) return;
		try {
			raiseAll(context);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Village Builder is not laid out as this test knows it", e);
		}
	}

	private static void raiseAll(ClientGameTestContext context) throws ReflectiveOperationException {
		if (!FabricLoader.getInstance().isModLoaded("village-builder")) {
			System.out.println("[BuilderCastles] SKIPPED: Village Builder is not in this game");
			return;
		}
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creation -> {
			creation.setSeed("2");
			creation.setGenerateStructures(false);
			creation.setAllowCommands(true);
			creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			world.getServer().runOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos flat = Pictures.flattest(level, new BlockPos(0, 64, 0), "minecraft:plains", 1200, 44);
				if (flat == null) throw new AssertionError("no plains within reach to stand a castle on");
				Map<Identifier, Object> entries = castles();
				List<String> faults = new ArrayList<>();
				for (VillagerCastleDesigner.Size size : VillagerCastleDesigner.Size.values()) {
					Object entry = entries.remove(Identifier.fromNamespaceAndPath("village-castles", "villager_castle_" + size.id()));
					if (entry == null) faults.add("Village Builder has no " + size.id() + " castle");
					else raise(level, flat, size, entry, faults);
				}
				if (!entries.isEmpty()) faults.add("castles of no known size: " + entries.keySet());
				if (!faults.isEmpty()) throw new AssertionError(String.join("; ", faults));
			});
		}
		context.waitTicks(10);
	}

	private static Map<Identifier, Object> castles() throws ReflectiveOperationException {
		Object registry = Class.forName(BUILDER + "Main").getField("STRUCTURE_REGISTRY").get(null);
		Map<Identifier, Object> castles = new HashMap<>();
		for (Object entry : (List<?>) registry.getClass().getMethod("getAll").invoke(registry)) {
			Identifier id = (Identifier) entry.getClass().getMethod("id").invoke(entry);
			if (id.getNamespace().equals("village-castles")) castles.put(id, entry);
		}
		return castles;
	}

	private static void raise(ServerLevel level, BlockPos middle, VillagerCastleDesigner.Size size, Object entry, List<String> faults) throws ReflectiveOperationException {
		int wide = (int) entry.getClass().getMethod("clearanceSize").invoke(entry);
		BlockPos corner = middle.offset(-wide / 2, 0, -wide / 2);
		Map<BlockPos, BlockState> before = new LinkedHashMap<>();
		for (BlockPos pos : BlockPos.betweenClosed(corner.offset(-ROUND, -24, -ROUND), corner.offset(wide + ROUND, 50, wide + ROUND))) before.put(pos.immutable(), level.getBlockState(pos));

		Class<?> provider = Class.forName(BUILDER + "api.BuildPlanProvider");
		Object builder = Class.forName(BUILDER + "Main").getField("BUILDING_MANAGER").get(null);
		boolean built;
		try {
			built = (boolean) builder.getClass().getMethod("placeBuildPlan", ServerLevel.class, BlockPos.class, provider, String.class, int.class, BlockPos.class)
				.invoke(builder, level, corner, entry.getClass().getMethod("planProvider").invoke(entry), "plains", wide, middle.offset(0, 0, 60));
		} catch (InvocationTargetException e) {
			throw new AssertionError("Village Builder threw raising the " + size.id() + " castle", e.getCause());
		}
		if (built) walk(level, middle, wide, size, before, faults);
		else faults.add("Village Builder would not raise the " + size.id() + " castle");

		for (BlockPos pos : before.keySet()) if (level.getBlockEntity(pos) instanceof Container box) box.clearContent();
		before.forEach((pos, state) -> level.setBlock(pos, state, 2 | 16));
	}

	private static void walk(ServerLevel level, BlockPos middle, int wide, VillagerCastleDesigner.Size size, Map<BlockPos, BlockState> before, List<String> faults) {
		List<BlockPos> starts = new ArrayList<>();
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos out = middle.relative(side, wide / 2 + 12);
			starts.add(Pictures.ground(level, out.getX(), out.getZ()));
		}
		Supplier<Walk> up = () -> Walk.through(level, middle, wide / 2 + ROUND, starts);
		Walk walk = up.get();
		BlockPos last = null;
		int chests = 0, beds = 0, changed = 0;
		for (var was : before.entrySet()) {
			BlockPos pos = was.getKey();
			BlockState state = level.getBlockState(pos);
			if (state != was.getValue()) changed++;
			boolean chest = state.is(Blocks.CHEST);
			if (!chest && !(state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD)) continue;
			if (chest) { chests++; last = pos; } else beds++;
			if (!walk.beside(pos)) faults.add("nobody can walk to the " + size.id() + " castle's " + (chest ? "chest" : "bed") + " at " + pos.toShortString());
		}
		int sleeps = switch (size) { case SMALL -> 2; case MEDIUM -> 4; case LARGE -> 8; };
		int keeps = size == VillagerCastleDesigner.Size.LARGE ? 2 : 1;
		if (chests < keeps) faults.add("the " + size.id() + " castle stands with " + chests + " chests");
		if (beds != sleeps) faults.add("the " + size.id() + " castle stands with " + beds + " beds");
		if (last != null) Walk.stopsAtWalls(level, last, up);
		System.out.println("[BuilderCastles] " + size.id() + ": " + changed + " blocks changed, " + chests + " chests, " + beds + " beds");
	}
}
