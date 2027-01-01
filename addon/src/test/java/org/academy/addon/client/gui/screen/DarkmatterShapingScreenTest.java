package org.academy.addon.client.gui.screen;

import org.academy.addon.client.darkmatter.DarkmatterClientState;
import org.academy.addon.common.darkmatter.network.SyncDarkmatterStatePacket;
import org.junit.jupiter.api.Test;
import org.misaka.MisakaNetworkClient;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DarkmatterShapingScreenTest {
    @Test
    void shapingReceivesLevelChangesThroughTheClientNetworkAndClearsOnDisconnect() {
        DarkmatterClientState.init();
        try {
            for (int level = 1; level <= 5; level++) {
                MisakaNetworkClient.NETWORK_MANAGER.dispatchPacket(new SyncDarkmatterStatePacket(
                        level, level * 50, level * 20, false, 10, 3, 2));
                assertEquals(level, DarkmatterClientState.level());
                assertEquals(level * 50, DarkmatterClientState.totalPoints());
                assertEquals(level * 20, DarkmatterClientState.alphaPoints());
            }
            DarkmatterClientState.clearLocal();
            assertEquals(0, DarkmatterClientState.level());
            assertEquals(0, DarkmatterClientState.totalPoints());
            assertEquals(0.0f, DarkmatterClientState.naturalMatter());
        } finally {
            MisakaNetworkClient.NETWORK_MANAGER.unregister(DarkmatterClientState.class);
            DarkmatterClientState.clearLocal();
        }
    }

    @Test
    void modifierTooltipWidthStaysInsideSmallScreens() {
        assertEquals(180, DarkmatterShapingScreen.modifierTooltipTextWidth(640));
        assertEquals(96, DarkmatterShapingScreen.modifierTooltipTextWidth(120));
        assertEquals(1, DarkmatterShapingScreen.modifierTooltipTextWidth(20));
    }
}
