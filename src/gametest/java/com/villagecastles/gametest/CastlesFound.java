package com.villagecastles.gametest;

import com.villagecastles.generator.ancient.Plan;
import com.villagecastles.worldgen.AncientCastlePiece;
import justfatlard.pandorical.gametest.ServerSmoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Castles the world made by itself, found as Village Quests finds the one it sends a player to see, and visited:
 * its chests are there, and a player in the middle of it is close enough to the place the search names to have
 * arrived. The search names a corner of the chunk the castle was sited from, not the castle. With Village Quests in
 * the game its own errand says whether the player has arrived, by its own numbers.
 */
public final class CastlesFound implements FabricClientGameTest {
	/** The first of them in this world is a hilltop hold 34 blocks from the corner named, about as far as a castle can be. */
	private static final int CASTLES = 3;
	private static final int VILLAGES = 81;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!ServerSmoke.full()) return;
		try {
			findAndVisit(context);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("Village Quests is not laid out as this test knows it", e);
		}
	}

	private static void findAndVisit(ClientGameTestContext context) throws ReflectiveOperationException {
		boolean quests = FabricLoader.getInstance().isModLoaded("village-quests-justfatlard");
		if (!quests) System.out.println("[CastlesFound] SKIPPED the scouting errand itself: Village Quests is not in this game, so its numbers are taken as read");
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creation -> {
			creation.setSeed("3");
			creation.setGenerateStructures(true);
			creation.setAllowCommands(true);
			creation.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
		}).create()) {
			Set<BlockPos> named = new LinkedHashSet<>();
			var connection = world.getConnection();
			world.getServer().runOnServer(s -> {
				ServerLevel level = s.overworld();
				Errand errand = quests ? Errand.read() : new Errand(ResourceKey.create(Registries.STRUCTURE,
					Identifier.fromNamespaceAndPath("village-castles", "ancient_castle")), 1, 1200, 48);
				var castle = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(errand.castle);
				// Where villages might stand, further apart than one is ever sent.
				for (int i = 0; i < VILLAGES && named.size() < CASTLES; i++) {
					BlockPos village = new BlockPos((i % 9 - 4) * 2600, 64, (i / 9 - 4) * 2600);
					BlockPos place = level.findNearestMapStructure(HolderSet.direct(castle), village, errand.cells, false);
					if (place == null || !within(village, place, errand.furthest) || !named.add(place)) continue;
					visit(level, connection.getServerPlayer(), castle.value(), village, place, errand, quests);
				}
			});
			connection.waitForClientboundPackets();
			context.waitTicks(20);
			if (named.size() < CASTLES) throw new AssertionError("only " + named.size() + " castles near " + VILLAGES + " places a village could be");
		}
		context.waitTicks(10);
	}

	private static void visit(ServerLevel level, ServerPlayer player, Structure castle, BlockPos village, BlockPos place, Errand errand, boolean quests) throws ReflectiveOperationException {
		var start = level.getChunk(place).getStartForStructure(castle);
		if (start == null || start.getPieces().isEmpty()) throw new AssertionError("no castle was sited from " + place.toShortString() + ", where one is said to be");
		var box = start.getBoundingBox();
		for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
		Plan plan = ((AncientCastlePiece) start.getPieces().getFirst()).draw();
		if (plan.chests().isEmpty()) throw new AssertionError("the castle at " + place.toShortString() + " has no chest");
		double furthest = 0;
		for (Plan.Chest chest : plan.chests()) {
			if (!level.getBlockState(chest.pos()).is(Blocks.CHEST)) {
				throw new AssertionError("the castle at " + place.toShortString() + " has " + level.getBlockState(chest.pos()) + " for a chest at " + chest.pos().toShortString());
			}
			furthest = Math.max(furthest, Math.sqrt(chest.pos().distSqr(place.atY(chest.pos().getY()))));
		}
		BlockPos middle = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, box.getCenter());
		BlockPos outside = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, place.offset(-errand.near - 1, 0, 0));
		if (!within(middle, place, errand.near)) {
			throw new AssertionError("the middle of the castle at " + middle.toShortString() + " is more than " + errand.near + " from " + place.toShortString() + ", where a player is sent");
		}
		if (quests) {
			Object quest = errand.quest(village, place);
			if (arrives(quest, player, outside)) throw new AssertionError("a player short of the castle has already seen it");
			if (!arrives(quest, player, middle)) throw new AssertionError("a player in the middle of the castle has not arrived");
			if (!(boolean) quest.getClass().getMethod("checkCompletion", ServerPlayer.class).invoke(quest, player)) throw new AssertionError("a castle seen does not finish the errand");
		}
		System.out.printf("[CastlesFound] a castle at %s, sent to %s: middle %.0f away, furthest chest %.0f, counted within %d%s%n", middle.toShortString(), place.toShortString(),
			Math.sqrt(middle.distSqr(place.atY(middle.getY()))), furthest, errand.near, quests ? ", and the errand agrees" : "");
	}

	private static boolean arrives(Object quest, ServerPlayer player, BlockPos at) throws ReflectiveOperationException {
		player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
		if (!player.blockPosition().equals(at)) throw new AssertionError("the player is at " + player.blockPosition().toShortString() + ", not " + at.toShortString());
		return (boolean) quest.getClass().getMethod("whileCarried", ServerPlayer.class).invoke(quest, player);
	}

	private static boolean within(BlockPos here, BlockPos there, int blocks) {
		return here.distSqr(there.atY(here.getY())) <= (double) blocks * blocks;
	}

	/** What the scouting errand looks for and how near is near enough. */
	private record Errand(ResourceKey<Structure> castle, int cells, int furthest, int near) {
		private static final String CLASS = "justfatlard.village_quests.quest.CastleScoutQuest";

		@SuppressWarnings("unchecked")
		static Errand read() throws ReflectiveOperationException {
			return new Errand((ResourceKey<Structure>) constant("CASTLE"), (int) constant("SEARCH_CELLS"), (int) constant("FURTHEST"), (int) constant("NEAR"));
		}

		private static Object constant(String name) throws ReflectiveOperationException {
			Field field = Class.forName(CLASS).getDeclaredField(name);
			field.setAccessible(true);
			return field.get(null);
		}

		Object quest(BlockPos village, BlockPos place) throws ReflectiveOperationException {
			return Class.forName(CLASS).getConstructor(String.class, UUID.class, BlockPos.class, BlockPos.class).newInstance("Test", new UUID(0, 7), village, place);
		}
	}
}
