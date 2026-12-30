package org.academy.internal.client.animation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.HumanoidArm;
import net.neoforged.fml.ModList;
import org.academy.api.common.ability.SkillCastPoseId;
import org.academy.api.common.ability.WingPose;
import org.academy.internal.client.misaka.MisakaCarryClient;
import org.academy.internal.client.time.TemporalAnimationHistory;
import org.academy.internal.common.world.effect.StatusEffects;
import org.jspecify.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.Map;

public final class YsmAnimationClient {
    static final int MIRRORED = 64;
    private static volatile Map<AbstractClientPlayer, Pose> poses = Map.of();

    private YsmAnimationClient() {}

    public static void tick() {
        if (!ModList.get().isLoaded("yes_steve_model")) return;
        var level = Minecraft.getInstance().level;
        if (level == null) {
            poses = Map.of();
            return;
        }
        var next = new IdentityHashMap<AbstractClientPlayer, Pose>();
        for (var player : level.players()) {
            var cast = castLevel(player);
            var flight = flightLevel(player);
            if (cast != 0 || flight != 0) next.put(player, new Pose(cast, flight));
        }
        poses = next;
    }

    private static int castLevel(AbstractClientPlayer player) {
        var cast = SkillCastAnimationClient.sampleFirstPerson(player);
        if (cast == null || cast.pose() == SkillCastPoseId.NONE
                || MisakaCarryClient.shouldApplyCarryArmPose(player.getId())) {
            return 0;
        }
        boolean mirrored = cast.mirrorHand() ^ (player.getMainArm() == HumanoidArm.LEFT);
        return cast.pose().ordinal() + (mirrored ? MIRRORED : 0);
    }

    private static int flightLevel(AbstractClientPlayer player) {
        var playback = WingFlightAnimationClient.playback(player.getId());
        if (!TemporalAnimationHistory.playing(player)) {
            if (playback == null && WingFlightAnimationClient.requestedPose(player) == WingPose.IDLE) return 0;
            playback = WingFlightAnimationClient.sample(player, 1.0F);
        }
        return playback == null ? 0 : playback.phase().ordinal();
    }

    public static @Nullable MobEffectInstance sample(AbstractClientPlayer player, Holder<MobEffect> signal) {
        var pose = poses.get(player);
        if (pose == null) return null;
        int level = signal.is(StatusEffects.CAST_ANIMATION.getKey()) ? pose.cast : pose.flight;
        return level == 0 ? null : new MobEffectInstance(signal, 1, level - 1, false, false, false);
    }

    private record Pose(int cast, int flight) {}
}
