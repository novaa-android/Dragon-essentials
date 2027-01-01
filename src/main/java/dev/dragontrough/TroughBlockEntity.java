package dev.dragontrough;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;
import java.util.UUID;

public class TroughBlockEntity extends BaseContainerBlockEntity {
    private static final String NEXT_MEAL = "dragontrough_next_meal";
    private static final int SIZE = 9;

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    /** Dragons eat until their hunger reaches this percentage. */
    private int target = 100;
    /** How many hunger bars (10 points each) must be gone before a dragon starts eating. */
    private int startBars = 1;
    private static final String EATING = "dragontrough_eating";

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return index == 0 ? target : startBars;
        }

        @Override
        public void set(int index, int value) {
            if (index == 0) {
                target = value;
            } else {
                startBars = value;
            }
            setChanged();
        }

        @Override
        public int getCount() {
            return 2;
        }
    };

    public TroughBlockEntity(BlockPos pos, BlockState state) {
        super(DragonTrough.TROUGH_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TroughBlockEntity trough) {
        // Look once a second, not every tick.
        if (!(level instanceof ServerLevel server) || level.getGameTime() % 20 != 0 || trough.isEmpty()) {
            return;
        }
        AABB area = new AABB(pos).inflate(DragonTrough.RADIUS.get());
        List<TamableAnimal> dragons = server.getEntitiesOfClass(TamableAnimal.class, area, d ->
                d.isAlive() && d.isTame() && d.getOwnerUUID() != null && !d.isVehicle()
                        && BuiltInRegistries.ENTITY_TYPE.getKey(d.getType()).getNamespace().equals("bookofdragons"));

        long now = level.getGameTime();
        for (TamableAnimal dragon : dragons) {
            if (dragon.getPersistentData().getLong(NEXT_MEAL) > now) {
                continue;
            }
            int food = DragonHunger.of(dragon);
            if (food < 0) {
                continue;
            }
            if (food >= trough.target) {
                dragon.getPersistentData().remove(EATING);
                continue;
            }
            // Wait until enough bars are gone, then keep going until the target.
            if (food <= 100 - trough.startBars * 10) {
                dragon.getPersistentData().putBoolean(EATING, true);
            }
            if (!dragon.getPersistentData().getBoolean(EATING)) {
                continue;
            }
            trough.feed(server, dragon, now);
        }
    }

    /** Feeds one item the same way a right-click by the owner would. */
    private void feed(ServerLevel level, TamableAnimal dragon, long now) {
        for (int slot = 0; slot < SIZE; slot++) {
            ItemStack stack = items.get(slot);
            if (stack.isEmpty() || !dragon.isFood(stack)) {
                continue;
            }

            UUID owner = dragon.getOwnerUUID();
            FakePlayer feeder = FakePlayerFactory.get(level, new GameProfile(owner, "[Trough]"));
            feeder.setPos(dragon.getX(), dragon.getY(), dragon.getZ());
            feeder.getInventory().clearContent();

            ItemStack held = stack.copyWithCount(1);
            feeder.setItemInHand(InteractionHand.MAIN_HAND, held);
            feeder.interactOn(dragon, InteractionHand.MAIN_HAND);
            feeder.stopRiding();

            ItemStack after = feeder.getItemInHand(InteractionHand.MAIN_HAND);
            boolean eaten = after.isEmpty() || !ItemStack.isSameItemSameComponents(after, stack);
            if (eaten) {
                stack.shrink(1);
                setChanged();
                level.playSound(null, dragon.blockPosition(), SoundEvents.GENERIC_EAT,
                        SoundSource.NEUTRAL, 1.0F, 0.8F);
            }
            // Give back leftovers such as empty buckets or bowls.
            for (ItemStack left : feeder.getInventory().items) {
                if (!left.isEmpty() && (eaten || !ItemStack.isSameItemSameComponents(left, stack))) {
                    net.minecraft.world.level.block.Block.popResource(level, worldPosition.above(), left.copy());
                }
            }
            feeder.getInventory().clearContent();

            // If the dragon turned it down, wait a little before offering again.
            long wait = eaten ? DragonTrough.FEED_INTERVAL.get() * 20L : 200L;
            dragon.getPersistentData().putLong(NEXT_MEAL, now + wait);
            return;
        }
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> newItems) {
        items = newItems;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.dragontrough.feeding_trough");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return new TroughMenu(id, inventory, this, data);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        target = tag.contains("FeedTarget") ? tag.getInt("FeedTarget") : 100;
        startBars = tag.contains("StartBars") ? tag.getInt("StartBars") : 1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("FeedTarget", target);
        tag.putInt("StartBars", startBars);
    }
}
