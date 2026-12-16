package io.github.SanWhite0.archessential.menu;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.block.entity.ResearchTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ResearchTableMenu extends AbstractContainerMenu {
    private static final int TABLE_SLOTS = 5;
    private final Container container;
    private final ContainerData data;

    public ResearchTableMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, findTable(inventory, buffer.readBlockPos()));
    }

    private static ResearchTableBlockEntity findTable(Inventory inventory, BlockPos pos) {
        if (inventory.player.level().getBlockEntity(pos) instanceof ResearchTableBlockEntity table) return table;
        throw new IllegalStateException("Research table block entity missing at " + pos);
    }

    public ResearchTableMenu(int id, Inventory inventory, ResearchTableBlockEntity table) {
        this(id, inventory, table, table.getData());
    }

    private ResearchTableMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ArchessentialCraft.RESEARCH_TABLE_MENU.get(), id);
        checkContainerSize(container, TABLE_SLOTS);
        checkContainerDataCount(data, 3);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);

        addSlot(new Slot(container, ResearchTableBlockEntity.INPUT, 28, 59) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return container.canPlaceItem(getSlotIndex(), stack);
            }
        });
        addIngredientSlot(ResearchTableBlockEntity.PAPER, 89, 112, Items.PAPER);
        addIngredientSlot(ResearchTableBlockEntity.FEATHER, 113, 112, Items.FEATHER);
        addIngredientSlot(ResearchTableBlockEntity.INK, 137, 112, Items.INK_SAC);
        addSlot(new Slot(container, ResearchTableBlockEntity.OUTPUT, 184, 59) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 34 + col * 18, 137 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 34 + col * 18, 195));
        }
        addDataSlots(data);
    }

    private void addIngredientSlot(int index, int x, int y, net.minecraft.world.item.Item item) {
        addSlot(new Slot(container, index, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(item);
            }
        });
    }

    public boolean canStart() {
        return !isActive() && container.getItem(ResearchTableBlockEntity.OUTPUT).isEmpty()
                && !container.getItem(ResearchTableBlockEntity.INPUT).isEmpty()
                && container.getItem(ResearchTableBlockEntity.PAPER).is(Items.PAPER)
                && container.getItem(ResearchTableBlockEntity.FEATHER).is(Items.FEATHER)
                && container.getItem(ResearchTableBlockEntity.INK).is(Items.INK_SAC);
    }

    public boolean isActive() {
        return data.get(2) != 0;
    }

    public int getSequence() {
        return data.get(0);
    }

    public int getProgress() {
        return data.get(1);
    }

    public boolean hasOutput() {
        return !container.getItem(ResearchTableBlockEntity.OUTPUT).isEmpty();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(container instanceof ResearchTableBlockEntity table)) return false;
        if (id < 0 || id > 3) return false;
        if (player.level().isClientSide) return true;
        if (id == 0) {
            table.start();
        } else {
            table.selectSymbol(id - 1);
        }
        broadcastChanges();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original = slot.getItem();
        ItemStack copy = original.copy();
        if (index < TABLE_SLOTS) {
            if (!moveItemStackTo(original, TABLE_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            int destination = original.is(Items.PAPER) ? ResearchTableBlockEntity.PAPER
                    : original.is(Items.FEATHER) ? ResearchTableBlockEntity.FEATHER
                    : original.is(Items.INK_SAC) ? ResearchTableBlockEntity.INK
                    : ResearchTableBlockEntity.INPUT;
            if (!container.canPlaceItem(destination, original)
                    || !moveItemStackTo(original, destination, destination + 1, false)) return ItemStack.EMPTY;
        }
        if (original.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, original);
        return copy;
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
