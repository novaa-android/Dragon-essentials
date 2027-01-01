package dev.dragontrough.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stops vanilla from snapping a dragon leash when it is stretched too far. */
@Mixin(Mob.class)
public abstract class MobLeashMixin {
    @Inject(method = "leashTooFarBehaviour", at = @At("HEAD"), cancellable = true, require = 0)
    private void dragontrough$neverSnap(CallbackInfo callback) {
        if (((Entity) (Object) this).getPersistentData().getBoolean("dragontrough_leash")) {
            callback.cancel();
        }
    }
}
