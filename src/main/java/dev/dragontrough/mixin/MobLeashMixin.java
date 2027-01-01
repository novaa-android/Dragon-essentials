package dev.dragontrough.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes a dragon leash refuse to come off unless the player takes it off. */
@Mixin(Mob.class)
public abstract class MobLeashMixin implements Leashable {
    private boolean dragontrough$guarded() {
        Entity self = (Entity) (Object) this;
        if (!self.getPersistentData().getBoolean("dragontrough_leash") || !self.isAlive()) {
            return false;
        }
        // Still let go if the holder is gone: player died or left, or the fence was removed.
        Entity holder = getLeashHolder();
        return holder != null && holder.isAlive() && holder.level() == self.level();
    }

    // Replaces the default from Leashable, so every attempt to drop the lead passes through here.
    @Override
    public void dropLeash(boolean broadcast, boolean dropItem) {
        if (!dragontrough$guarded()) {
            Leashable.super.dropLeash(broadcast, dropItem);
        }
    }

    @Inject(method = "leashTooFarBehaviour", at = @At("HEAD"), cancellable = true, require = 0)
    private void dragontrough$neverSnap(CallbackInfo callback) {
        if (dragontrough$guarded()) {
            callback.cancel();
        }
    }
}
