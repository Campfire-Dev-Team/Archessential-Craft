package io.github.SanWhite0.archessential.alchemy.machine;

import io.github.SanWhite0.archessential.alchemy.AlchemyMachineEntity;
import io.github.SanWhite0.archessential.alchemy.Essences;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Saved recipe job. The NBT keys match the former AlchemyMachineEntity.Job. */
public final class MachineJob {
    public final String recipe, fingerprint;
    public final int[] aspects, use;
    public final int mana, power, duration;
    public final List<ItemStack> results;

    public MachineJob(String recipe, String fingerprint, int[] aspects, int mana, int power, int duration, int[] use, List<ItemStack> results) {
        this.recipe = recipe;
        this.fingerprint = fingerprint;
        this.aspects = aspects;
        this.mana = mana;
        this.power = power;
        this.duration = duration;
        this.use = use;
        this.results = results.stream().map(ItemStack::copy).toList();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Recipe", recipe);
        tag.putString("Fingerprint", fingerprint);
        tag.putIntArray("Aspects", aspects);
        tag.putIntArray("Use", use);
        tag.putInt("Mana", mana);
        tag.putInt("Power", power);
        tag.putInt("Duration", duration);
        ListTag list = new ListTag();
        results.forEach(item -> list.add(item.save(new CompoundTag())));
        tag.put("Results", list);
        return tag;
    }

    public static MachineJob load(CompoundTag tag) {
        int[] use = Arrays.copyOf(tag.getIntArray("Use"), AlchemyMachineEntity.SLOTS);
        List<ItemStack> results = new ArrayList<>();
        ListTag list = tag.getList("Results", 10);
        for (int i = 0; i < list.size(); i++) results.add(ItemStack.of(list.getCompound(i)));
        return new MachineJob(tag.getString("Recipe"), tag.getString("Fingerprint"), Essences.load(tag, "Aspects"),
                Math.max(0, tag.getInt("Mana")), Math.max(0, tag.getInt("Power")),
                Math.max(1, tag.getInt("Duration")), use, results);
    }
}
