package eu.tango.scamscreener.marketguard.hud;

import eu.tango.scamscreener.marketguard.MarketGuardConfig;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Constructor;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class HudEditorScreenTest {
    @AfterEach
    void reset() {
        MarketGuardConfig.setPlayerHudPreset("trade");
    }

    @Test
    void changingThePresetListsItsRowsOnly() throws Exception {
        MarketGuardConfig.setPlayerHudPreset("all");
        try (MockedStatic<Minecraft> minecraft = mockStatic(Minecraft.class)) {
            Minecraft client = mock(Minecraft.class);
            when(client.getLastInputType()).thenReturn(InputType.MOUSE);
            when(client.getNarrator()).thenReturn(mock(GameNarrator.class));
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            Constructor<HudEditorScreen> constructor = HudEditorScreen.class.getDeclaredConstructor(Screen.class, HudCustomization.HudId.class);
            constructor.setAccessible(true);
            HudEditorScreen screen = constructor.newInstance(null, HudCustomization.HudId.PLAYER);
            screen.init(428, 240);
            assertEquals(List.of(19, 0), rowCounts(screen));

            @SuppressWarnings("unchecked")
            CycleButton<String> preset = (CycleButton<String>) screen.children().stream()
                    .filter(CycleButton.class::isInstance).findFirst().orElseThrow();
            preset.onPress(mock(InputWithModifiers.class));

            assertEquals("trade", MarketGuardConfig.getPlayerHudPreset());
            assertEquals(List.of(4, 0), rowCounts(screen));
        }
    }

    private static List<Integer> rowCounts(HudEditorScreen screen) {
        return screen.children().stream()
                .filter(ContainerObjectSelectionList.class::isInstance)
                .map(list -> ((ContainerObjectSelectionList<?>) list).children().size())
                .toList();
    }
}
