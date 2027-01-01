package dev.dragontrough;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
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
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A lead for wild or your own dragons that doesn't stay broken. The dragon is pulled along,
 * and if the lead comes off without the player asking, it is put straight back.
 */
final class DragonLeash {
    private static final String LEASHED = "dragontrough_leash";
    private static final String HOLDER = "dragontrough_holder";
    private static final String POST = "dragontrough_post";
    private static final double KEEP_WITHIN = 6.0;

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DragonLeash::onUse);
        NeoForge.EVENT_BUS.addListener(DragonLeash::beforeTick);
        NeoForge.EVENT_BUS.addListener(DragonLeash::afterTick);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onKnotUse);
        NeoForge.EVENT_BUS.addListener(DragonLeash::onKnotHit);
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
            dragon.dropLeash(true, false);
            dragon.getPersistentData().remove(LEASHED);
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
            dragon.getPersistentData().putUUID(HOLDER, player.getUUID());
            dragon.getPersistentData().remove(POST);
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
            return;
        }
        if (dragon.isVehicle()) {
            return;
        }
        // Drag it toward the holder, harder the further the lead is stretched. Never teleport.
        double speed = Math.min((distance - KEEP_WITHIN) * 0.15, 1.5);
        Vec3 pull = holder.position().subtract(dragon.position()).normalize().scale(speed);
        // Climb over whatever is in the way.
        if (dragon.horizontalCollision) {
            pull = pull.add(0, 0.5, 0);
        }
        dragon.move(MoverType.SELF, pull);
        dragon.getNavigation().stop();
        dragon.fallDistance = 0;
    }

    /** Remembers who or what holds the lead, and puts it back if it came off by itself. */
    private static void afterTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof TamableAnimal dragon)
                || !(dragon.level() instanceof ServerLevel level)
                || !dragon.getPersistentData().getBoolean(LEASHED)) {
            return;
        }
        var data = dragon.getPersistentData();
        if (dragon.getLeashData() != null) {
            Entity holder = dragon.getLeashHolder();
            if (holder instanceof Player player) {
                data.putUUID(HOLDER, player.getUUID());
                data.remove(POST);
            } else if (holder instanceof LeashFenceKnotEntity knot) {
                data.putLong(POST, knot.getPos().asLong());
                data.remove(HOLDER);
            }
            return;
        }

        Entity holder = null;
        if (data.contains(POST)) {
            BlockPos post = BlockPos.of(data.getLong(POST));
            if (level.getBlockState(post).is(BlockTags.FENCES)) {
                holder = LeashFenceKnotEntity.getOrCreateKnot(level, post);
            }
        } else if (data.hasUUID(HOLDER)) {
            Player player = level.getPlayerByUUID(data.getUUID(HOLDER));
            if (player != null && player.isAlive()) {
                holder = player;
            }
        }

        // The plain lead that fell off is either removed or swapped for a dragon leash.
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, dragon.getBoundingBox().inflate(4),
                e -> e.getAge() <= 2 && e.getItem().is(Items.LEAD))) {
            if (holder != null) {
                item.discard();
            } else {
                item.setItem(new ItemStack(DragonTrough.LEASH.get()));
            }
            break;
        }

        if (holder == null) {
            forget(dragon);
            return;
        }
        dragon.setLeashedTo(holder, true);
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
            dragon.dropLeash(true, false);
            forget(dragon);
            dragon.spawnAtLocation(DragonTrough.LEASH.get());
        }
    }

    private static void forget(Entity dragon) {
        dragon.getPersistentData().remove(LEASHED);
        dragon.getPersistentData().remove(HOLDER);
        dragon.getPersistentData().remove(POST);
    }

    private static boolean isDragon(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("bookofdragons");
    }
}
