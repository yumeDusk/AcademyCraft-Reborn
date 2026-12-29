package org.academy.internal.server.damage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.academy.api.common.damage.SkillDamageSource;
import org.academy.api.server.damage.HealthDamageObservations;
import org.academy.api.server.entity.EntityDeathService;
import org.academy.api.server.entity.VitalSuppressionService;
import org.academy.internal.common.ability.accelerator.reflection.ActorVectorReflection;
import org.academy.internal.common.ability.accelerator.reflection.VectorHealthLedger;
import org.academy.internal.common.ability.accelerator.skills.lv4.VectorReflection;
import org.academy.internal.common.ability.program.ProgramDamage;
import org.academy.internal.common.authority.CallerAuthority;
import org.academy.internal.common.entitycontrol.BossBarSuppressionBridge;
import org.academy.internal.common.entitycontrol.EntityControlApi;
import org.academy.internal.common.entitycontrol.TrueHealthOffsetRuntime;
import org.academy.internal.common.world.damagesource.*;
import org.academy.internal.server.config.GenericConfig;
import org.academy.internal.server.entity.CommittedDeathNotifications;

import java.util.Optional;


public final class DamageObservationBinding implements HealthDamageObservations.Provider {
    @Override
    public Optional<Boolean> reduceSkill(LivingEntity subject, DamageSource source, float amount) {
        if (DamageTypes.usesVerifiedTrueHealth(source)) return Optional.empty();
        return ProgramDamage.reduceSkill(subject, source, amount);
    }

    @Override
    public boolean settleCustomStorageDamage(LivingEntity subject, DamageSource source,
                                             float beforeHealth, float intendedDamage, boolean hurtApplied) {
        if (subject == null || subject.level().isClientSide() || subject.isRemoved()
                || !Float.isFinite(beforeHealth) || !(beforeHealth > 0.0f)
                || !Float.isFinite(intendedDamage) || !(intendedDamage > 0.0f)
                || Float.isFinite(VitalSuppressionService.protectedHealth(subject))) {
            return false;
        }
        BossBarSuppressionBridge.bindEntity(subject);
        boolean academyOwned = source instanceof SkillDamageSource || DamageTypes.isAcademyDamage(source);
        if (!academyOwned) return false;

        boolean hackActive = VectorHealthLedger.isReadGuardActive();
        boolean calibratedCustom = "calibrated_storage".equals(EntityControlApi.describeTrueHealthLocator(subject));
        if (!hackActive && !calibratedCustom) return false;

        float admitted = HealthDamageObservations.admittedDamage(subject, source, intendedDamage);
        if (!Float.isFinite(admitted) || !(admitted > 0.0f)) return false;
        float expected = Math.max(0.0f, beforeHealth - admitted);
        float current = EntityControlApi.getAuthoritativeHealth(subject);
        if (!Float.isFinite(current)) return false;

        if (!hackActive) {
            // Standalone ACR (no hack): only settle when the entity's normal hurt() accepted the hit
            // (or VEC/true-health damage is being applied) yet the custom backing storage rolled back / did not drop.
            boolean trueHealth = DamageTypes.usesVerifiedTrueHealth(source);
            if (!hurtApplied && !trueHealth) return false;
            if (current <= expected + 0.05f) {
                BossBarSuppressionBridge.syncBossBars(subject);
                return false;
            }
            // If normal hurt() partially reduced health (e.g. under boss damageCap), respect that reduction
            // for regular damage; only apply calibrated write when regular hurt() was completely swallowed/rolled back.
            if (!trueHealth && current < beforeHealth - 0.05f) {
                BossBarSuppressionBridge.syncBossBars(subject);
                return false;
            }
            boolean wrote = EntityControlApi.setTrueHealth(subject, expected);
            BossBarSuppressionBridge.syncBossBars(subject);
            return wrote;
        }

        // With academy_hack active: default mode writes directly to calibrated backing storage & syncs BossBars.
        // Full VitalSuppressionService projection fallback is disabled by default and opt-in via server config.
        boolean allowVitalSuppression = GenericConfig.isHackAllDamageVitalSuppressionEnabled();
        if (current <= expected + 0.05f) {
            BossBarSuppressionBridge.syncBossBars(subject);
            if (expected <= 0.05f && subject.isAlive() && subject.level() instanceof ServerLevel serverLevel) {
                EntityDeathService.completeLethalDamage(serverLevel, subject, source);
            }
            return false;
        }
        boolean wrote = EntityControlApi.setTrueHealth(subject, expected);
        float afterWrite = EntityControlApi.getAuthoritativeHealth(subject);
        boolean reducedToExpected = wrote && Float.isFinite(afterWrite) && afterWrite <= expected + 0.05f;
        if (!reducedToExpected && allowVitalSuppression) {
            VitalSuppressionService.acquireExpected(
                    subject,
                    ResourceLocation.fromNamespaceAndPath("academy", "hack_damage_bypass"),
                    200,
                    expected);
        }
        BossBarSuppressionBridge.syncBossBars(subject);
        if (expected <= 0.05f && (reducedToExpected || allowVitalSuppression)
                && subject.isAlive() && subject.level() instanceof ServerLevel serverLevel) {
            EntityDeathService.completeLethalDamage(serverLevel, subject, source);
        }
        return wrote || allowVitalSuppression;
    }

    @Override
    public boolean bypassesAbsorption(DamageSource source) {
        return DamageTypes.bypassesAbsorption(source);
    }

    @Override
    public boolean isAcademyDamage(DamageSource source) {
        return DamageTypes.isAcademyDamage(source);
    }

    @Override
    public void post(LivingEntity target, DamageSource source) {
        CommittedDeathNotifications.post(target, source);
    }

    @Override
    public void completeProjectedDamage(LivingEntity subject, DamageSource source, float damage, float total) {
        SkillDamageUtil.completeProjectedDamage(subject, source, damage, total);
    }

    @Override
    public void completeDamageFeedback(LivingEntity subject, DamageSource source, boolean died) {
        SkillDamageUtil.completeDamageFeedback(subject, source, died);
    }

    @Override
    public void complete(LivingEntity subject, DamageContainer completion, boolean notifyTaken) {
        DamageCompletionDeclaration.complete(subject, completion, notifyTaken);
    }

    @Override
    public boolean protectedInstance(LivingEntity subject) {
        return ActorVectorReflection.protectedInstance(subject);
    }

    @Override
    public boolean permitsLethal(DamageSource source, LivingEntity actor, LivingEntity target) {
        return ProgramDamage.permitsLethal(source, actor, target);
    }

    @Override
    public float effectiveHealth(LivingEntity subject) {
        return TrueHealthOffsetRuntime.effectiveHealth(subject);
    }

    @Override
    public boolean installIntent(LivingEntity subject, float remaining) {
        return TrueHealthOffsetRuntime.installIntent(subject, remaining);
    }

    @Override
    public boolean overridesHealth(LivingEntity subject) {
        return TrueHealthOffsetRuntime.overridesHealth(subject);
    }

    @Override
    public boolean isHurtNotification(LivingEntity subject) {
        return TrueDamageCompatibility.isHurtNotification(subject);
    }

    @Override
    public String describeTrueHealthLocator(LivingEntity subject) {
        return EntityControlApi.describeTrueHealthLocator(subject);
    }

    @Override
    public boolean admitsVector() {
        return CallerAuthority.after(HealthDamageObservations.class, "recordVectorAdmission").isOriginalClass(VectorReflection.Server.class);
    }

    @Override
    public boolean admitsCompletion() {
        return CallerAuthority.after(HealthDamageObservations.class, "recordDeathCompleted").isAcademy();
    }

    @Override
    public boolean admitsIntent() {
        return CallerAuthority.after(HealthDamageObservations.class, "projectTrueHealthIntent").isOriginalClass(CTAEntityActuallyHurt.class);
    }
}
