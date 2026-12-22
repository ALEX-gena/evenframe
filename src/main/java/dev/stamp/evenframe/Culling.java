package dev.stamp.evenframe;

import java.lang.reflect.Field;

import net.fabricmc.loader.api.FabricLoader;

/** The switch behind EntityCulling's debug toggle key. */
final class Culling {
	private static final Field ENABLED = find();

	private static Field find() {
		if (!FabricLoader.getInstance().isModLoaded("entityculling")) {
			return null;
		}
		try {
			return Class.forName("dev.tr7zw.entityculling.versionless.EntityCullingVersionlessBase").getField("enabled");
		} catch (ReflectiveOperationException e) {
			EvenFrame.LOGGER.warn("Can't switch EntityCulling, its internals changed", e);
			return null;
		}
	}

	static boolean isAvailable() {
		return ENABLED != null;
	}

	static boolean isEnabled() {
		try {
			return ENABLED != null && ENABLED.getBoolean(null);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	static void setEnabled(boolean enabled) {
		try {
			if (ENABLED != null) {
				ENABLED.setBoolean(null, enabled);
			}
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}
}
