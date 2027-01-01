package dev.dragontrough;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;

public class TroughMenu extends AbstractContainerMenu {
    public static final int LESS = 0;
    public static final int MORE = 1;
    public static final int FEWER_BARS = 2;
    public static final int MORE_BARS = 3;
    private static final int SIZE = 9;

    private final Container container;
    private final ContainerData data;

    /** Used by the client; the real contents are sent over by the server. */
    public TroughMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(SIZE), new SimpleContainerData(2));
    }

    public TroughMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(DragonTrough.TROUGH_MENU.get(), id);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);

        for (int i = 0; i < SIZE; i++) {
            addSlot(new Slot(container, i, 8 + i * 18, 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 49 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 107));
        }
        addDataSlots(data);
    }

    public int target() {
        return data.get(0);
    }

    public int startBars() {
        return data.get(1);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button == FEWER_BARS || button == MORE_BARS) {
            int change = button == MORE_BARS ? 1 : -1;
            data.set(1, Mth.clamp(data.get(1) + change, 1, 9));
            return true;
        }
        if (button != LESS && button != MORE) {
            return false;
        }
        int step = button == MORE ? 10 : -10;
        data.set(0, Mth.clamp(data.get(0) + step, 10, 100));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < SIZE
                ? moveItemStackTo(stack, SIZE, slots.size(), true)
                : moveItemStackTo(stack, 0, SIZE, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }
}
