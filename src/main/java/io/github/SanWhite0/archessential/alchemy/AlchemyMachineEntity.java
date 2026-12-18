package io.github.SanWhite0.archessential.alchemy;

import io.github.SanWhite0.archessential.alchemy.machine.MachineBehavior;
import io.github.SanWhite0.archessential.alchemy.machine.MachineFluidStorage;
import io.github.SanWhite0.archessential.alchemy.machine.MachineJob;
import io.github.SanWhite0.archessential.magic.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.*;
import org.jetbrains.annotations.Nullable;
import java.util.*;

public final class AlchemyMachineEntity extends BlockEntity implements MenuProvider {
    public static final int SLOTS = 22, FUEL = 6, BOTTLES = 7, OUT = 8, END_OUT = 12, ESSENCE = 12, CATALYST = 13;
    public static final int[] INPUTS={0,1,2,3,4,5,7,12,14,15,16,17};
    public static final int[] OUTPUTS={8,9,10,11,18,19,20,21};
    public static boolean isInput(int slot) { return java.util.Arrays.stream(INPUTS).anyMatch(i -> i==slot); }
    public static boolean isOutput(int slot) { return java.util.Arrays.stream(OUTPUTS).anyMatch(i -> i==slot); }
    public static final TagKey<Block> HEAT = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("archessential", "alchemical_heat_sources"));
    public final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (isOutput(slot)) return false;
            if (locked(slot)) return false;
            if (kind()==MachineKind.FURNACE || kind()==MachineKind.MIXER)
                return isInput(slot) || (slot==CATALYST && kind()==MachineKind.FURNACE);
            if (slot==0) return true;
            if (kind()==MachineKind.DISTILLER && slot==FUEL) return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING)>0;
            return kind()==MachineKind.DISTILLER && slot==BOTTLES && stack.is(Items.GLASS_BOTTLE);
        }
        @Override public int getSlotLimit(int slot) { return kind()==MachineKind.CRUCIBLE && slot==0 ? 1 : super.getSlotLimit(slot); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return locked(slot) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }
    };
    public final int[] aspects = new int[7];
    public int mana, progress, duration, burn, turbulence, selected = -1, status;
    /** Identifies what the shared progress belongs to; null means no active source. */
    public String crucibleSourceKey;
    public boolean enabled = true, licensed, drainAll;
    private MachineJob job;
    private final MachineBehavior behavior;
    private final MachineFluidStorage fluidStorage = new MachineFluidStorage(this::crucibleFluidCapacity, this::fluidChanged);
    private final Map<Direction, LazyOptional<IItemHandler>> sided = new EnumMap<>(Direction.class);
    private LazyOptional<IItemHandler> all = LazyOptional.of(() -> inventory);
    private LazyOptional<ManaPort> manaPort = LazyOptional.of(this::makeManaPort);
    private LazyOptional<IFluidHandler> fluidHandler = LazyOptional.of(() -> fluidStorage);

    private int crucibleFluidCapacity() {
        return kind() == MachineKind.CRUCIBLE ? AlchemyConfig.CRUCIBLE_FLUID_CAPACITY.get() : 0;
    }

    private void fluidChanged() {
        setChanged();
    }

    private ManaPort makeManaPort() {
        return new ManaPort() {
            public int receive(int amount, boolean simulate) {
                if (amount <= 0 || level == null || level.isClientSide) return 0;
                int accepted = Math.min(amount, Math.max(0, capacity() - stored()));
                if (!simulate) { mana += accepted; setChanged(); }
                return accepted;
            }
            public int stored() { return mana + (job == null ? 0 : job.mana); }
            public int capacity() { return AlchemyConfig.MANA_CAPACITY.get(); }
        };
    }

    public AlchemyMachineEntity(BlockPos pos, BlockState state) {
        super(AlchemyContent.ENTITY.get(), pos, state);
        behavior = MachineBehavior.of(kind());
        for (Direction side : Direction.values()) sided.put(side, LazyOptional.of(() -> new SidedInventory(side)));
    }
    public MachineKind kind() { return ((AlchemyMachineBlock)getBlockState().getBlock()).kind; }
    private boolean locked(int slot) { return job != null && (isInput(slot) || slot == CATALYST || job.use[slot] > 0); }
    public MachineFluidStorage fluidStorage() { return fluidStorage; }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap == ManaPort.CAPABILITY && (kind() == MachineKind.FURNACE || kind() == MachineKind.MIXER)) return manaPort.cast();
        if (cap == ForgeCapabilities.FLUID_HANDLER && kind() == MachineKind.CRUCIBLE) return fluidHandler.cast();
        if (cap == ForgeCapabilities.ITEM_HANDLER) return (side == null ? all : sided.get(side)).cast();
        return super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() {
        super.invalidateCaps(); all.invalidate(); manaPort.invalidate(); fluidHandler.invalidate(); sided.values().forEach(LazyOptional::invalidate);
    }
    @Override public void reviveCaps() {
        super.reviveCaps(); all = LazyOptional.of(() -> inventory);
        manaPort = LazyOptional.of(this::makeManaPort);
        fluidHandler = LazyOptional.of(() -> fluidStorage);
        for (Direction side : Direction.values()) sided.put(side, LazyOptional.of(() -> new SidedInventory(side)));
    }
    private final class SidedInventory implements IItemHandler {
        private final int[] slots;
        SidedInventory(Direction side) {
            slots = side == Direction.UP ? ((kind()==MachineKind.FURNACE || kind()==MachineKind.MIXER)?INPUTS:new int[]{0})
                    : side == Direction.DOWN ? (kind()==MachineKind.DISTILLER?java.util.stream.IntStream.concat(Arrays.stream(OUTPUTS),java.util.stream.IntStream.of(FUEL)).toArray():OUTPUTS) : new int[]{6,7,12,13};
        }
        @Override public int getSlots() { return slots.length; }
        @Override public ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(slots[slot]); }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slots[slot]); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return inventory.isItemValid(slots[slot], stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return inventory.insertItem(slots[slot], stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isOutput(slots[slot]) || (slots[slot]==FUEL && inventory.getStackInSlot(FUEL).is(Items.BUCKET)) ? inventory.extractItem(slots[slot], amount, simulate) : ItemStack.EMPTY;
        }
    }
    public static void tick(Level world, BlockPos pos, BlockState state, AlchemyMachineEntity machine) {
        machine.serverTick();
    }
    private void serverTick() {
        status = 0;
        if (burn > 0) burn--;
        behavior.preTick(this);
        if (behavior.pausable() && (!enabled || level.hasNeighborSignal(worldPosition))) {
            status = 1; updateActive(false); setChanged(); return;
        }
        if (!licensed && AlchemyConfig.REQUIRE_RESEARCH.get()) {
            status = 8; updateActive(false); return;
        }
        fluidStorage.clampToCapacity();
        behavior.process(this);
        updateActive(status == 2);
        if (level.getGameTime() % 20 == 0) level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        setChanged();
    }
    private void updateActive(boolean active) {
        BlockState state = getBlockState();
        boolean filled = Arrays.stream(aspects).anyMatch(value -> value > 0) || !fluidStorage.isEmpty();
        if (state.getValue(AlchemyMachineBlock.ACTIVE) != active || state.getValue(AlchemyMachineBlock.FILLED) != filled)
            level.setBlock(worldPosition, state.setValue(AlchemyMachineBlock.ACTIVE, active).setValue(AlchemyMachineBlock.FILLED, filled), 3);
    }

    public InteractionResult useCrucible(ServerPlayer player, InteractionHand hand) {
        return behavior.use(this, player, hand);
    }

    public void syncActiveState() {
        updateActive(status == 2);
    }

    public int reservedMana() {
        return job == null ? 0 : job.mana;
    }

    /** Job state stays on the entity so saves and behavior classes share one source of truth. */
    public MachineJob getJob() {
        return job;
    }

    public void setJob(MachineJob job) {
        this.job = job;
    }

    public void cancel() {
        behavior.cancel(this);
    }

    public int largestAspect() {
        int max = -1;
        for (int i = 0; i < 7; i++) if (aspects[i] > 0 && (max < 0 || aspects[i] > aspects[max])) max = i;
        return max;
    }
    public boolean exportBottle() {
        return behavior.exportBottle(this);
    }
    public boolean charge(ServerPlayer player) {
        int reserved = job == null ? 0 : job.mana;
        int amount = Math.min(50, Math.min(AlchemyConfig.MANA_CAPACITY.get() - mana - reserved, ManaSystem.current(player)));
        if (amount <= 0 || !ManaSystem.tryConsume(player, amount)) return false;
        mana += amount; setChanged(); return true;
    }
    public int comparator() {
        if (job != null) return Math.min(15, 1 + progress * 14 / Math.max(1, job.duration));
        if (kind() == MachineKind.CRUCIBLE && status == 2 && duration > 0)
            return Math.min(15, 1 + progress * 14 / duration);
        return Arrays.stream(aspects).anyMatch(i -> i > 0) || !fluidStorage.isEmpty() ? 1 : 0;
    }
    public void dropContents() {
        cancel();
        for (int i = 0; i < SLOTS; i++) Containers.dropItemStack(level, worldPosition.getX()+.5, worldPosition.getY()+.5, worldPosition.getZ()+.5, inventory.getStackInSlot(i).copy());
        for (int i = 0; i < 7; i++) for (int remaining = aspects[i]; remaining > 0; remaining -= 16)
            Containers.dropItemStack(level, worldPosition.getX()+.5, worldPosition.getY()+.5, worldPosition.getZ()+.5, Essences.residue(i, Math.min(16, remaining)));
    }
    public final ContainerData data = new ContainerData() {
        @Override public int getCount() { return 19; }
        @Override public int get(int i) {
            if (i >= 10 && i < 17) return aspects[i-10];
            return switch(i) { case 0 -> kind().ordinal(); case 1 -> progress; case 2 -> duration; case 3 -> mana;
                case 4 -> burn; case 5 -> turbulence; case 6 -> selected; case 7 -> status; case 8 -> enabled ? 1 : 0;
                case 9 -> job != null ? 1 : 0; case 17 -> licensed ? 1 : 0; case 18 -> drainAll ? 1 : 0; default -> 0; };
        }
        @Override public void set(int index, int value) {}
    };
    @Override public Component getDisplayName() { return Component.translatable("block.archessential." + kind().id); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory player, Player owner) { return kind()==MachineKind.CRUCIBLE?null:new AlchemyMenu(id, player, this); }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT()); tag.putIntArray("Aspects", aspects);
        tag.putInt("Mana", mana); tag.putInt("Progress", progress); tag.putInt("Duration", duration); tag.putInt("Burn", burn);
        tag.putInt("Turbulence", turbulence); tag.putInt("Selected", selected);
        tag.putBoolean("Enabled", enabled); tag.putBoolean("Licensed", licensed); tag.putBoolean("DrainAll", drainAll);
        tag.putInt("Schema",2);
        if (job != null) tag.put("Job", job.save());
        if (crucibleSourceKey != null) tag.putString("CrucibleSource", crucibleSourceKey);
        if (!fluidStorage.isEmpty()) tag.put("Tank", fluidStorage.save());
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        CompoundTag inv=tag.getCompound("Inventory").copy(); inv.putInt("Size",SLOTS);
        inventory.deserializeNBT(inv);
        System.arraycopy(Essences.load(tag,"Aspects"), 0, aspects, 0, 7);
        mana = Math.max(0, tag.getInt("Mana")); progress = Math.max(0,tag.getInt("Progress"));
        duration = Math.max(0,tag.getInt("Duration")); burn = Math.max(0,tag.getInt("Burn"));
        turbulence = Math.max(0,tag.getInt("Turbulence"));
        selected = Math.max(-1,Math.min(6,tag.getInt("Selected")));
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled"); licensed = tag.getBoolean("Licensed"); drainAll = tag.getBoolean("DrainAll");
        crucibleSourceKey = tag.contains("CrucibleSource", 8) ? tag.getString("CrucibleSource") : null;
        fluidStorage.load(tag.getCompound("Tank"));
        job = tag.contains("Job", 10) ? MachineJob.load(tag.getCompound("Job")) : null;
        if(tag.getInt("Schema")<2 && job!=null) cancel();
    }
}
