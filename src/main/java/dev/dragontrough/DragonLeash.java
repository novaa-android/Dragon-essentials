package dev.dragontrough;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A lead for wild or your own dragons that doesn't stay broken. The dragon is pulled along,
 * and the lead only snaps if a block holds the dragon back (see beforeTick).
 */
final class DragonLeash {
    private static final String LEASHED = "dragontrough_leash";
    private static final double KEEP_WITHIN = 6.0;
    private static final String STUCK = "dragontrough_stuck";
    private static final double SNAP_BEYOND = 10.0;
    private static final int SNAP_AFTER_TICKS = 20;

    /** True only while playing the snap sound, so the muting below lets it through. */
    private static boolean snapping;

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DragonLeash::onUse);
        NeoForge.EVENT_BUS.addListener(DragonLeash::beforeTick);
        NeoForge.EVENT_BUS.addListener(DragonLeash::afterTick);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onKnotUse);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onKnotHit);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onSound);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onDamageCheck);
    }

    private static void onUse(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (target instanceof PartEntity<?> part) {
            target = part.getParent();
        }
        if (!(target instanceof TamableAnimal dragon) || !isDragon(dragon)) {
            return;
        }
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        boolean ours = dragon.getPersistentData().getBoolean(LEASHED);

        // Take it off again. The client doesn't know about our mark, so the server decides.
        if (!event.getLevel().isClientSide && ours && dragon.getLeashHolder() == player) {
            forget(dragon);
            dragon.dropLeash(true, false);
            if (!player.getAbilities().instabuild) {
                ItemStack back = new ItemStack(DragonTrough.LEASH.get());
                if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
            finish(event);
            return;
        }

        if (!stack.is(DragonTrough.LEASH.get()) || (dragon.isTame() && !dragon.isOwnedBy(player))) {
            return;
        }
        if (!event.getLevel().isClientSide) {
            if (dragon.getLeashData() != null) {
                return;
            }
            dragon.setLeashedTo(player, true);
            dragon.getPersistentData().putBoolean(LEASHED, true);
            dragon.setOrderedToSit(false);
            dragon.playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0F, 1.0F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        finish(event);
    }

    private static void finish(PlayerInteractEvent.EntityInteract event) {
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    private static void beforeTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof TamableAnimal dragon) || dragon.level().isClientSide
                || !dragon.getPersistentData().getBoolean(LEASHED)) {
            return;
        }
        Entity holder = dragon.getLeashHolder();
        if (holder == null || holder.level() != dragon.level()) {
            return;
        }
        double distance = dragon.distanceTo(holder);
        if (distance <= KEEP_WITHIN) {
            dragon.getPersistentData().remove(STUCK);
            return;
        }
        if (dragon.isVehicle()) {
            return;
        }
        // Drag it toward the holder, harder the further the lead is stretched. Never teleport.
        double speed = Math.min((distance - KEEP_WITHIN) * 0.15, 1.5);
        Vec3 pull = holder.position().subtract(dragon.position()).normalize().scale(speed);
        int stuck = dragon.getPersistentData().getInt(STUCK);
        // Try a short hop over whatever is in the way.
        if (dragon.horizontalCollision && stuck < 4) {
            pull = pull.add(0, 0.5, 0);
        }
        dragon.move(MoverType.SELF, pull);
        dragon.getNavigation().stop();
        dragon.fallDistance = 0;

        // Snaps only when a block has held it for a second with the lead stretched too far.
        double now = dragon.distanceTo(holder);
        boolean blocked = (dragon.horizontalCollision || dragon.verticalCollision)
                && distance - now < speed * 0.25;
        stuck = blocked ? stuck + 1 : 0;
        dragon.getPersistentData().putInt(STUCK, stuck);
        if (stuck >= SNAP_AFTER_TICKS && now > SNAP_BEYOND) {
            forget(dragon);
            dragon.dropLeash(true, false);
            dragon.spawnAtLocation(DragonTrough.LEASH.get());
            snapping = true;
            dragon.playSound(SoundEvents.LEASH_KNOT_BREAK, 1.0F, 1.0F);
            snapping = false;
        }
    }

    /** If the holder is gone and the lead dropped, drop a dragon leash instead of a plain lead. */
    private static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TamableAnimal dragon) || dragon.level().isClientSide
                || !dragon.getPersistentData().getBoolean(LEASHED) || dragon.getLeashData() != null) {
            return;
        }
        forget(dragon);
        for (ItemEntity item : dragon.level().getEntitiesOfClass(ItemEntity.class,
                dragon.getBoundingBox().inflate(4),
                e -> e.getAge() <= 2 && e.getItem().is(Items.LEAD))) {
            item.setItem(new ItemStack(DragonTrough.LEASH.get()));
            break;
        }
    }

    /** Stray fire, arrows and dragon attacks can't break a post that holds a leashed dragon. */
    private static void onDamageCheck(EntityInvulnerabilityCheckEvent event) {
        if (event.getEntity() instanceof LeashFenceKnotEntity knot && !knot.level().isClientSide
                && !(event.getSource().getEntity() instanceof Player)
                && !knot.level().getEntitiesOfClass(TamableAnimal.class, knot.getBoundingBox().inflate(32),
                        d -> d.getLeashHolder() == knot && d.getPersistentData().getBoolean(LEASHED)).isEmpty()) {
            event.setInvulnerable(true);
        }
    }

    /** Right-clicking the knot without leading a dragon means "untie". */
    private static void onKnotUse(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof LeashFenceKnotEntity knot) || event.getLevel().isClientSide) {
            return;
        }
        Player player = event.getEntity();
        boolean leading = !event.getLevel().getEntitiesOfClass(TamableAnimal.class,
                knot.getBoundingBox().inflate(16), d -> d.getLeashHolder() == player).isEmpty();
        if (!leading) {
            untie(knot);
        }
    }

    private static void onKnotHit(AttackEntityEvent event) {
        if (event.getTarget() instanceof LeashFenceKnotEntity knot && !knot.level().isClientSide) {
            untie(knot);
        }
    }

    /** Lets the lead drop normally (and turn back into a dragon leash). */
    private static void untie(LeashFenceKnotEntity knot) {
        for (TamableAnimal dragon : knot.level().getEntitiesOfClass(TamableAnimal.class,
                knot.getBoundingBox().inflate(16), d -> d.getLeashHolder() == knot)) {
            forget(dragon);
            dragon.dropLeash(true, false);
            dragon.spawnAtLocation(DragonTrough.LEASH.get());
        }
    }

    /** Silences the knot-breaking sound around dragons; other animals keep it. */
    private static void onSound(PlayLevelSoundEvent.AtPosition event) {
        if (snapping || event.getSound() == null || event.getSound().value() != SoundEvents.LEASH_KNOT_BREAK) {
            return;
        }
        Level level = event.getLevel();
        AABB near = new AABB(event.getPosition(), event.getPosition()).inflate(24);
        if (!level.getEntitiesOfClass(TamableAnimal.class, near, DragonLeash::isDragon).isEmpty()) {
            event.setCanceled(true);
        }
    }

    private static void forget(Entity dragon) {
        dragon.getPersistentData().remove(LEASHED);
        dragon.getPersistentData().remove(STUCK);
    }

    private static boolean isDragon(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("bookofdragons");
    }
}
