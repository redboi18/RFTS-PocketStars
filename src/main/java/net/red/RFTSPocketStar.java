package net.red;

import dev.ryanhcode.sable.platform.SableEventPlatform;
import net.fabricmc.api.ModInitializer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.util.Identifier;

import net.red.physics.PhysicsStar;
import net.red.physics.SpherePhysicsObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RFTSPocketStar implements ModInitializer {
	@Override
	public void onInitialize() {
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
			if (entity instanceof PhysicsStar star) star.rftsAddon$removeBody();
		});

		SableEventPlatform.INSTANCE.onPostPhysicsTick(SpherePhysicsObject::solveAll);
	}
}
