package io.github.SanWhite0.archessential.magic;

/** Formulae from Basic Studies. Concrete spells and their combat events come later. */
public final class SpellDamage {
    /** Entry point for spells: the elixir modifies spell power, not the core's base damage. */
    public static double effectivePower(net.minecraft.world.entity.LivingEntity caster, double spellPower) {
        return spellPower * io.github.SanWhite0.archessential.alchemy.AlchemyEffects.power(caster);
    }

    public static int cooldownTicks(net.minecraft.world.entity.LivingEntity caster, int baseTicks) {
        return io.github.SanWhite0.archessential.alchemy.AlchemyEffects.cooldown(caster, baseTicks);
    }
    private SpellDamage() {
    }

    public static double chargeProgress(double elapsed, double baseChargeTime) {
        return baseChargeTime <= 0 ? 1.0 : Math.min(1.0, Math.max(0.0, elapsed / baseChargeTime));
    }

    /** 5% base chance, increased by 2 percentage points per luck level, capped at 50%. */
    public static double criticalChance(double luck) {
        return Math.min(0.50, Math.max(0.0, 0.05 + luck * 0.02));
    }

    public static double instant(double baseDamage, double spellPower, double chargeProgress,
                                 double criticalBonus, double spellResistance, double damageModifier) {
        double charge = Math.min(1.0, Math.max(0.0, chargeProgress));
        double resistance = Math.min(100.0, Math.max(0.0, spellResistance));
        return (baseDamage + spellPower) * (1.0 + charge * charge)
                * (1.0 + Math.max(0.0, criticalBonus)) * (1.0 - resistance / 100.0)
                * (1.0 + damageModifier);
    }

    public static double channeled(double baseDamage, double spellPower, double criticalBonus,
                                   double spellResistance, double damageModifier) {
        double resistance = Math.min(100.0, Math.max(0.0, spellResistance));
        return (baseDamage + spellPower) * (1.0 + Math.max(0.0, criticalBonus))
                * (1.0 - resistance / 100.0) * (1.0 + damageModifier);
    }
}
