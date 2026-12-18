package io.github.SanWhite0.archessential.magic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import io.github.SanWhite0.archessential.ArchessentialCraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

/** Loads fluid aspect values from data/<namespace>/fluid_aspects/*.json. Values are per 1000 mB. */
@Mod.EventBusSubscriber(modid = ArchessentialCraft.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FluidAspectData extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(ArchessentialCraft.MOD_ID + "/fluid_aspects");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static volatile Map<ResourceLocation, AspectVector> VALUES = Map.of();

    public FluidAspectData() {
        super(GSON, "fluid_aspects");
    }

    @SubscribeEvent
    public static void addReloadListener(AddReloadListenerEvent event) {
        event.addListener(new FluidAspectData());
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        VALUES = AspectTableLoader.load(files, "fluid", "fluid", LOGGER);
        LOGGER.info("Loaded aspect values for {} fluids", VALUES.size());
    }

    public static Optional<AspectVector> forFluid(ResourceLocation fluidId) {
        return Optional.ofNullable(VALUES.get(fluidId));
    }

    public static Optional<AspectVector> forFluid(Fluid fluid) {
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid);
        Optional<AspectVector> direct = id == null ? Optional.empty() : forFluid(id);
        if (direct.isPresent() || !(fluid instanceof FlowingFluid flowing)) return direct;
        Fluid source = flowing.getSource();
        if (source == fluid) return Optional.empty();
        ResourceLocation sourceId = ForgeRegistries.FLUIDS.getKey(source);
        return sourceId == null ? Optional.empty() : forFluid(sourceId);
    }
}
