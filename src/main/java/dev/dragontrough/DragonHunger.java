package dev.dragontrough;

import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;

/**
 * Asks FAUNA Engine how full a creature is. Uses reflection so that building this add-on
 * does not need a copy of the FAUNA Engine jar.
 */
final class DragonHunger {
    private static Method of;
    private static Method food;
    private static boolean broken;

    /** Hunger from 0 to 100, or -1 if it can't be read. */
    static int of(Entity entity) {
        if (broken) {
            return -1;
        }
        try {
            if (of == null) {
                Class<?> hunger = Class.forName("net.magister.liberanimalium.body.needs.Hunger");
                food = hunger.getMethod("food");
                of = hunger.getMethod("of", Entity.class);
            }
            Object part = of.invoke(null, entity);
            return part == null ? -1 : (int) food.invoke(part);
        } catch (ReflectiveOperationException | LinkageError e) {
            broken = true;
            org.slf4j.LoggerFactory.getLogger(DragonTrough.ID)
                    .error("Can't read dragon hunger, the trough is off. Was FAUNA Engine updated?", e);
            return -1;
        }
    }
}
