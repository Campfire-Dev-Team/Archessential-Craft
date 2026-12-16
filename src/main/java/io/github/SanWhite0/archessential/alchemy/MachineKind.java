package io.github.SanWhite0.archessential.alchemy;

public enum MachineKind {
    CRUCIBLE("alchemical_crucible"), DISTILLER("essence_distiller"),
    FURNACE("transmutation_furnace"), MIXER("potion_mixer");
    public final String id;
    MachineKind(String id) { this.id = id; }
}
