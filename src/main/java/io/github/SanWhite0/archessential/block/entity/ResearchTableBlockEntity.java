package io.github.SanWhite0.archessential.block.entity;

import io.github.SanWhite0.archessential.ArchessentialCraft;
import io.github.SanWhite0.archessential.menu.ResearchTableMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Random;

public final class ResearchTableBlockEntity extends BlockEntity implements Container, net.minecraft.world.MenuProvider {
    public static final int INPUT = 0;
    public static final int PAPER = 1;
    public static final int FEATHER = 2;
    public static final int INK = 3;
    public static final int OUTPUT = 4;
    private static final int SLOT_COUNT = 5;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final Random random = new Random();
    private int sequence;
    private int progress;
    private boolean active;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> sequence;
                case 1 -> progress;
                case 2 -> active ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> sequence = value;
                case 1 -> progress = value;
                case 2 -> active = value != 0;
                default -> { }
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public ResearchTableBlockEntity(BlockPos pos, BlockState state) {
        super(ArchessentialCraft.RESEARCH_TABLE_ENTITY.get(), pos, state);
    }

    public ContainerData getData() {
        return data;
    }

    public boolean canStart() {
        return !active && items.get(OUTPUT).isEmpty() && !items.get(INPUT).isEmpty()
                && items.get(PAPER).is(Items.PAPER) && items.get(FEATHER).is(Items.FEATHER)
                && items.get(INK).is(Items.INK_SAC);
    }

    public void start() {
        if (!canStart()) return;
        sequence = random.nextInt(27);
        progress = 0;
        active = true;
        setChanged();
    }

    public void selectSymbol(int symbol) {
        if (!active || symbol < 0 || symbol > 2 || !hasIngredients()) return;
        int expected = sequence / (int) Math.pow(3, progress) % 3;
        if (symbol != expected) {
            active = false;
            progress = 0;
        } else if (++progress == 3) {
            items.get(INPUT).shrink(1);
            items.get(PAPER).shrink(1);
            items.get(FEATHER).shrink(1);
            items.get(INK).shrink(1);
            items.set(OUTPUT, new ItemStack(ArchessentialCraft.RESEARCH_NOTES.get()));
            active = false;
            progress = 0;
        }
        setChanged();
    }

    private boolean hasIngredients() {
        return !items.get(INPUT).isEmpty() && items.get(PAPER).is(Items.PAPER)
                && items.get(FEATHER).is(Items.FEATHER) && items.get(INK).is(Items.INK_SAC)
                && items.get(OUTPUT).isEmpty();
    }

    private void resetChallenge() {
        active = false;
        progress = 0;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) if (!stack.isEmpty()) return false;
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) {
            if (slot != OUTPUT) resetChallenge();
            setChanged();
        }
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack removed = ContainerHelper.takeItem(items, slot);
        if (!removed.isEmpty()) {
            if (slot != OUTPUT) resetChallenge();
            setChanged();
        }
        return removed;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) stack.setCount(getMaxStackSize());
        if (slot != OUTPUT) resetChallenge();
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> !stack.is(ArchessentialCraft.RESEARCH_NOTES.get());
            case PAPER -> stack.is(Items.PAPER);
            case FEATHER -> stack.is(Items.FEATHER);
            case INK -> stack.is(Items.INK_SAC);
            default -> false;
        };
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) items.set(slot, ItemStack.EMPTY);
        resetChallenge();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.archessential.research_table");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ResearchTableMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("Sequence", sequence);
        tag.putInt("Progress", progress);
        tag.putBoolean("Active", active);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        ContainerHelper.loadAllItems(tag, items);
        sequence = tag.getInt("Sequence");
        progress = tag.getInt("Progress");
        active = tag.getBoolean("Active") && hasIngredients();
    }
}
