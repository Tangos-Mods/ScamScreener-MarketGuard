package eu.tango.scamscreener.marketguard.mixin;

import eu.tango.scamscreener.marketguard.MarketGuardConfig;
import eu.tango.scamscreener.marketguard.hud.PlayerHud;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.spongepowered.asm.mixin.injection.Inject;

import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mockStatic;

class AuctionHouseMixinTest {

    @AfterEach
    void clearPendingState() throws Exception {
        invoke("clearBinPurchaseFlowState");
        invoke("resetBypass");
    }

    /** A renamed target only fails when the game starts, so check the names against the Minecraft version under test. */
    @Test
    void everyInjectionTargetExists() {
        List<String> targets = Arrays.stream(AbstractContainerScreen.class.getDeclaredMethods())
                .map(method -> method.getName()
                        + MethodType.methodType(method.getReturnType(), method.getParameterTypes()).toMethodDescriptorString())
                .toList();

        for (Method handler : AuctionHouseMixin.class.getDeclaredMethods()) {
            Inject inject = handler.getAnnotation(Inject.class);
            if (inject == null) {
                continue;
            }
            for (String wanted : inject.method()) {
                assertTrue(targets.stream().anyMatch(target -> target.equals(wanted) || target.startsWith(wanted + "(")), wanted);
            }
        }
    }

    @Test
    void aDoubleClickCountsOnceTowardsTheBypass() throws Exception {
        invoke("scheduleBypass", 4);

        assertEquals(false, invoke("consumeBypass", ContainerInput.PICKUP));
        assertEquals(false, invoke("consumeBypass", ContainerInput.PICKUP_ALL));
        assertEquals(false, invoke("consumeBypass", ContainerInput.PICKUP));
        assertEquals(false, invoke("consumeBypass", ContainerInput.PICKUP_ALL));
        assertEquals(true, invoke("consumeBypass", ContainerInput.PICKUP));
    }

    @Test
    void confirmPurchaseCanConsumePendingItemIdFallback() throws Exception {
        invoke("rememberPendingConfirmPurchaseItemId", "FANCY_LEGGINGS");

        assertEquals(
                "FANCY_LEGGINGS",
                invoke("resolveAuctionItemId", null, "Confirm Purchase")
        );
        assertNull(invoke("resolveAuctionItemId", null, "Confirm Purchase"));
    }

    @Test
    void confirmPurchaseCanUseLastSeenBinItemIdFallback() throws Exception {
        invoke("rememberLastSeenBinItemId", "FANCY_LEGGINGS");

        assertEquals(
                "FANCY_LEGGINGS",
                invoke("resolveAuctionItemId", null, "Confirm Purchase")
        );
    }

    @Test
    void hudSlotScrapingRunsOncePerTickInsteadOfPerFrame() {
        List<String> injectedMethods = Arrays.stream(AuctionHouseMixin.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(Inject.class))
                .filter(Objects::nonNull)
                .flatMap(inject -> Arrays.stream(inject.method()))
                .toList();

        assertTrue(injectedMethods.contains("tick()V"));
        assertFalse(injectedMethods.contains("extractContents"));
    }

    @Test
    void itemSlotWorkIsSkippedWhileTheStackInstanceIsUnchanged() throws Exception {
        AuctionHouseMixin mixin = new AuctionHouseMixin() {};
        Method changed = AuctionHouseMixin.class.getDeclaredMethod("itemSlotStackChanged", ItemStack.class);
        changed.setAccessible(true);

        assertFalse((boolean) changed.invoke(mixin, (Object) null));
        assertTrue((boolean) changed.invoke(mixin, ItemStack.EMPTY));
        assertFalse((boolean) changed.invoke(mixin, ItemStack.EMPTY));
        assertTrue((boolean) changed.invoke(mixin, (Object) null));
    }

    @Test
    void playerIsOnlyRequestedWhenThePlayerHudIsShownOnTheScreen() throws Exception {
        AuctionHouseMixin mixin = new AuctionHouseMixin() {};
        Method show = AuctionHouseMixin.class.getDeclaredMethod("showPlayerHudIfAvailable", AbstractContainerScreen.class, String.class);
        show.setAccessible(true);
        List<String> configuredScreens = MarketGuardConfig.playerHudScreens;

        try (MockedStatic<PlayerHud> playerHud = mockStatic(PlayerHud.class)) {
            MarketGuardConfig.playerHudScreens = List.of("trade");
            show.invoke(mixin, null, "Pankraz01's Profile");
            playerHud.verifyNoInteractions();

            MarketGuardConfig.playerHudScreens = List.of("profile");
            show.invoke(mixin, null, "Pankraz01's Profile");
            playerHud.verify(() -> PlayerHud.show("Pankraz01", null));
        } finally {
            MarketGuardConfig.playerHudScreens = configuredScreens;
        }
    }

    private static Object invoke(String methodName, Object... args) throws Exception {
        Method method;
        if ("rememberPendingConfirmPurchaseItemId".equals(methodName)) {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName, String.class);
        } else if ("rememberLastSeenBinItemId".equals(methodName)) {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName, String.class);
        } else if ("scheduleBypass".equals(methodName)) {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName, int.class);
        } else if ("consumeBypass".equals(methodName)) {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName, ContainerInput.class);
        } else if ("resolveAuctionItemId".equals(methodName)) {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class, String.class);
        } else {
            method = AuctionHouseMixin.class.getDeclaredMethod(methodName);
        }
        method.setAccessible(true);
        return method.invoke(null, args);
    }
}
