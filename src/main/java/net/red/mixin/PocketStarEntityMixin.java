package net.red.mixin;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import doctor4t.rfts.RFTS;
import doctor4t.rfts.cca.PocketStarPhysicsComponent;
import doctor4t.rfts.cca.RFTSComponents;
import doctor4t.rfts.entity.PocketStarEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.red.physics.PhysicsStar;
import net.red.physics.SpherePhysicsObject;
import org.joml.*;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PocketStarEntity.class)
public abstract class PocketStarEntityMixin extends Entity implements PhysicsStar {
    @Unique private static final float RFTS_ADDON$RADIUS = 2.0F / 16.0F;

    @Shadow(remap = false) @Final private Quaterniond previousChasingOrientation;
    @Shadow(remap = false) @Final private Quaterniond chasingOrientation;
    @Shadow(remap = false) @Final private Vector3d previousChasingPosition;
    @Shadow(remap = false) @Final private Vector3d chasingPosition;

    @Unique private SpherePhysicsObject rftsAddon$body;
    @Unique private Vec3d rftsAddon$launchVelocity;
    @Unique private double rftsAddon$targetX, rftsAddon$targetY, rftsAddon$targetZ;
    @Unique private int rftsAddon$lerpSteps;
    @Unique private boolean rftsAddon$renderReady;

    private PocketStarEntityMixin(EntityType<?> type, World world) {
        super(type, world);
    }

    @Inject(method = "impulse", at = @At("HEAD"), remap = false)
    private void rftsAddon$storeThrow(Vec3d rotationVector, CallbackInfo ci) {
        this.rftsAddon$launchVelocity = rotationVector.multiply(0.3);
    }

    @Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;tick()V", shift = At.Shift.AFTER), cancellable = true)
    private void rftsAddon$physicsTick(CallbackInfo ci) {
        if (this.getWorld() instanceof ServerWorld world) {
            this.rftsAddon$serverTick(world);
        } else {
            this.rftsAddon$clientTick();
        }

        ci.cancel();
    }

    @Unique
    private void rftsAddon$serverTick(ServerWorld world) {
        PocketStarPhysicsComponent component = RFTSComponents.POCKET_STAR_PHYSICS.get(this);

        if (this.rftsAddon$body == null || !this.rftsAddon$body.isActive()) {
            SubLevelPhysicsSystem system = SubLevelPhysicsSystem.get(world);

            if (system == null) {
                return;
            }

            Pose3d pose = new Pose3d();
            pose.position().set(this.getX(), this.getY() + RFTS_ADDON$RADIUS, this.getZ());
            Quaternionf saved = component.getOrientation();
            pose.orientation().set(saved.x, saved.y, saved.z, saved.w);

            this.rftsAddon$body = new SpherePhysicsObject(pose, RFTS_ADDON$RADIUS, 1);
            system.addObject(this.rftsAddon$body);
            this.rftsAddon$throwBody(world);
        }

        this.rftsAddon$body.updatePose();

        Vector3dc pos = this.rftsAddon$body.getPose().position();
        Quaterniondc orientation = this.rftsAddon$body.getPose().orientation();

        this.setPosition(pos.x(), pos.y() - RFTS_ADDON$RADIUS, pos.z());

        Quaternionf rotation = new Quaternionf((float) orientation.x(), (float) orientation.y(), (float) orientation.z(), (float) orientation.w());

        if (!rotation.equals(component.getOrientation(), 0.0001f)) {
            component.setOrientation(rotation);
        }

        if (world.getRegistryKey().getValue().equals(RFTS.id("janus"))) {
            RigidBodyHandle handle = RigidBodyHandle.of(world, this.rftsAddon$body);

            if (handle != null) {
                double gravityScale = 0.35;

                Vector3d lift = DimensionPhysicsData.getGravity(world).mul(-(1.0 - gravityScale) / 20.0);
                handle.addLinearAndAngularVelocity(lift, new Vector3d());
            }
        }
    }

    @Unique
    private void rftsAddon$throwBody(ServerWorld world) {
        Vec3d velocity = this.rftsAddon$launchVelocity;

        if (velocity == null) {
            return;
        }

        RigidBodyHandle handle = RigidBodyHandle.of(world, this.rftsAddon$body);

        if (handle != null) {
            Vec3d spin = new Vec3d(0, 1, 0).crossProduct(velocity).multiply(0.15 / RFTS_ADDON$RADIUS); // https://www.youtube.com/watch?v=uUaexHgTsUU

            handle.addLinearAndAngularVelocity(
                    new Vector3d(velocity.x, velocity.y, velocity.z).mul(20),
                    new Vector3d(spin.x, spin.y, spin.z).mul(20)
            );
        }

        this.rftsAddon$launchVelocity = null;
    }

    @Override
    public void rftsAddon$removeBody() {
        if (this.rftsAddon$body != null && this.getWorld() instanceof ServerWorld world) {
            SubLevelPhysicsSystem system = SubLevelPhysicsSystem.get(world);

            if (system != null) {
                system.removeObject(this.rftsAddon$body);
            }
        }

        this.rftsAddon$body = null;
    }

    @Unique
    private void rftsAddon$clientTick() {
        if (this.rftsAddon$lerpSteps > 0) {
            double inverseLerpSteps = 1.0 / this.rftsAddon$lerpSteps;

            this.setPosition(
                    MathHelper.lerp(inverseLerpSteps, this.getX(), this.rftsAddon$targetX),
                    MathHelper.lerp(inverseLerpSteps, this.getY(), this.rftsAddon$targetY),
                    MathHelper.lerp(inverseLerpSteps, this.getZ(), this.rftsAddon$targetZ)
            );

            this.rftsAddon$lerpSteps--;
        }

        this.previousChasingPosition.set(this.chasingPosition);
        this.previousChasingOrientation.set(this.chasingOrientation);

        this.chasingPosition.set(this.getX(), this.getY() + RFTS_ADDON$RADIUS, this.getZ());
        this.chasingOrientation.set(RFTSComponents.POCKET_STAR_PHYSICS.get(this).getOrientation());

        if (!this.rftsAddon$renderReady) {
            this.previousChasingPosition.set(this.chasingPosition);
            this.previousChasingOrientation.set(this.chasingOrientation);

            this.rftsAddon$renderReady = true;
        }
    }

    @Override
    public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
        this.rftsAddon$targetX = x;
        this.rftsAddon$targetY = y;
        this.rftsAddon$targetZ = z;

        this.rftsAddon$lerpSteps = interpolationSteps;
    }
}
