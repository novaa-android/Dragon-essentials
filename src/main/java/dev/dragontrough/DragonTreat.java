package dev.dragontrough;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A treat that makes a dragon like you more. Dragons that have both had one recently,
 * close together, also warm to each other.
 */
final class DragonTreat {
    private static final String LAST_TREAT = "dragontrough_last_treat";
    private static final long COOLDOWN = 20 * 60;
    private static final long PAIR_WINDOW = 20 * 120;
    private static final double PAIR_RANGE = 16.0;

    static void register() {
        // Before the leash and the dragon's own right-click handling.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, DragonTreat::onUse);
    }

    private static void onUse(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (target instanceof PartEntity<?> part) {
            target = part.getParent();
        }
        if (!event.getItemStack().is(DragonTrough.TREAT.get())
                || !(target instanceof TamableAnimal dragon) || !isDragon(dragon)) {
            return;
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        long now = level.getGameTime();
        if (dragon.getPersistentData().contains(LAST_TREAT)
                && now - dragon.getPersistentData().getLong(LAST_TREAT) < COOLDOWN) {
            return; // Still enjoying the last one; the treat is kept.
        }

        Player player = event.getEntity();
        if (!DragonMind.befriend(dragon, player)) {
            return;
        }
        if (dragon.isTame() && dragon.isOwnedBy(player)) {
            DragonMind.addTrust(dragon, player);
        }
        dragon.getPersistentData().putLong(LAST_TREAT, now);
        if (!player.getAbilities().instabuild) {
            event.getItemStack().shrink(1);
        }
        level.playSound(null, dragon.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 1.0F);
        hearts(level, dragon);

        for (TamableAnimal other : level.getEntitiesOfClass(TamableAnimal.class,
                dragon.getBoundingBox().inflate(PAIR_RANGE),
                d -> d != dragon && d.isAlive() && isDragon(d) && d.getPersistentData().contains(LAST_TREAT)
                        && now - d.getPersistentData().getLong(LAST_TREAT) < PAIR_WINDOW)) {
            DragonMind.befriend(dragon, other);
            DragonMind.befriend(other, dragon);
            hearts(level, other);
        }
    }

    private static void hearts(ServerLevel level, Entity dragon) {
        level.sendParticles(ParticleTypes.HEART, dragon.getX(), dragon.getY() + dragon.getBbHeight(),
                dragon.getZ(), 6, 0.6, 0.3, 0.6, 0.0);
    }

    private static boolean isDragon(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("bookofdragons");
    }
}
