package dev.dragontrough;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/** Talks to FAUNA Engine by reflection, so building needs no copy of its jar. */
final class DragonMind {
    private static final String ROOT = "net.magister.liberanimalium.";
    /** Added to the owner's bond per treat. */
    private static final int TRUST_PER_TREAT = 100;

    /** Tells the dragon that "friend" gave it a gift, which softens fear and raises liking. */
    static boolean befriend(Entity dragon, Entity friend) {
        try {
            Class<?> mindClass = Class.forName(ROOT + "body.mind.Mind");
            Object mind = mindClass.getMethod("of", Entity.class).invoke(null, dragon);
            if (mind == null) {
                return false;
            }
            Class<?> kindClass = Class.forName(ROOT + "fauna.api.Kind");
            Class<?> deliveryClass = Class.forName(ROOT + "fauna.api.Delivery");
            Object gift = deliveryClass.getMethod("valueOf", String.class).invoke(null, "GIFT");
            Object kindness = Class.forName(ROOT + "fauna.api.Kindness")
                    .getConstructor(UUID.class, kindClass, Vec3.class, long.class, deliveryClass,
                            float.class, float.class)
                    .newInstance(friend.getUUID(),
                            mindClass.getMethod("kindOf", Entity.class).invoke(mind, friend),
                            friend.position(),
                            mindClass.getMethod("age").invoke(mind),
                            gift, 1.0F, 1.0F);
            var tell = mindClass.getMethod("tell", Record.class);
            // A treat counts for more than one ordinary gift.
            for (int i = 0; i < 3; i++) {
                tell.invoke(mind, kindness);
            }
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger(DragonTrough.ID).error("Dragon treat failed. Was FAUNA Engine updated?", e);
            return false;
        }
    }

    static void addTrust(Entity dragon, Player player) {
        try {
            Class<?> keepingClass = Class.forName(ROOT + "body.keeping.Keeping");
            Object keeping = keepingClass.getMethod("of", Entity.class).invoke(null, dragon);
            if (keeping == null) {
                return;
            }
            int bond = (int) keepingClass.getMethod("bond", UUID.class).invoke(keeping, player.getUUID());
            keepingClass.getMethod("setBond", UUID.class, int.class)
                    .invoke(keeping, player.getUUID(), bond + TRUST_PER_TREAT);
        } catch (ReflectiveOperationException | LinkageError e) {
            LoggerFactory.getLogger(DragonTrough.ID).error("Dragon treat couldn't raise trust.", e);
        }
    }
}
