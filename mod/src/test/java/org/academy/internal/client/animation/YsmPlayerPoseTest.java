package org.academy.internal.client.animation;

import org.academy.api.client.render.state.AvatarRenderState;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.animation.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class YsmPlayerPoseTest {
    private static final List<String> NAMES = List.of("Root", "UpBody", "Head", "RightArm", "LeftArm",
            "RightLeg", "LeftLeg", "RightLowerLeg", "LeftLowerLeg", "LeftFoot", "Hat");
    private final List<YsmPlayerPose.Bone> bones = NAMES.stream().<YsmPlayerPose.Bone>map(name -> () -> name).toList();
    private final YsmPlayerPose model = new YsmPlayerPose(bones);
    private final AvatarRenderState state = new AvatarRenderState();
    private final float[] input = new float[NAMES.size() * 12];

    @Test
    void hoverClearsFreeFallWithoutChangingAccessoriesScaleOrTheSourceFrame() {
        Arrays.fill(input, 0.75f);
        var original = input.clone();
        var frame = model.compose(input, state, Map.of(), null);
        assertArrayEquals(original, input);
        for (int i = 0; i < frame.length; i++) {
            boolean reset = i % 12 < 6 && !NAMES.get(i / 12).equals("Hat");
            assertEquals(reset ? 0 : original[i], frame[i], 0.00001f, "channel " + i);
        }
    }

    @Test
    void mapsFlightAxesAndKeepsTheItemUsePose() {
        var root = new BoneSnapshot(new GeoBone(null, "all", false, 0.0, false, false));
        root.updateRotation(1.25f, 0.5f, 0.25f);
        root.updateOffset(1, 2, 3);
        state.isUsingItem = true;
        int arm = NAMES.indexOf("RightArm") * 12;
        input[arm] = 0.8f;
        var frame = model.compose(input, state, Map.of("all", root), null);
        assertArrayEquals(new float[]{-1.25f, -0.5f, 0.25f, 1, 2, 3}, Arrays.copyOf(frame, 6));
        assertEquals(input[arm], frame[arm]);
    }

    @Test
    void ignoresIncompatibleSkeletonOrFrameLayout() {
        var incomplete = new YsmPlayerPose(bones.subList(1, bones.size()));
        var shortFrame = new float[input.length - 12];
        assertSame(shortFrame, incomplete.compose(shortFrame, state, Map.of(), null));
        assertSame(shortFrame, model.compose(shortFrame, state, Map.of(), null));
    }
}
