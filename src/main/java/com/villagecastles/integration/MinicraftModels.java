package com.villagecastles.integration;

import com.villagecastles.VillageCastles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import java.lang.reflect.Method;

/**
 * A model of the castle, made by Minicraft when it is installed: a miniature of the very castle it
 * stands in, on a plinth, on its great hall's dais or else in the room nearest its middle.
 *
 * <p>Reached by reflection, through Minicraft's {@code DreamMiniatures.standAt}, which takes only
 * vanilla types: no build dependency either way, and nothing happens without Minicraft.
 */
public final class MinicraftModels {
    private MinicraftModels() {}

    private static final String MINICRAFT = "minicraft-justfatlard";
    private static Method standAt;
    private static boolean missing;

    public static void castle(LevelAccessor level, BlockPos at, BlockState[][][] model) {
        Method stand = standAt();
        if (stand == null || model.length == 0) return;
        try {
            stand.invoke(null, level, at, model, "Castle Model", "plinth");
        } catch (ReflectiveOperationException e) {
            VillageCastles.LOGGER.warn("Minicraft could not make a castle model", e);
        }
    }

    private static synchronized Method standAt() {
        if (standAt != null || missing) return standAt;
        if (!FabricLoader.getInstance().isModLoaded(MINICRAFT)) {
            missing = true;
            return null;
        }
        try {
            standAt = Class.forName("justfatlard.minicraft.dream.DreamMiniatures").getMethod("standAt",
                LevelAccessor.class, BlockPos.class, BlockState[][][].class, String.class, String.class);
        } catch (ReflectiveOperationException e) {
            VillageCastles.LOGGER.warn("Minicraft is installed but has no way to stand a model; no castle model", e);
            missing = true;
        }
        return standAt;
    }
}
