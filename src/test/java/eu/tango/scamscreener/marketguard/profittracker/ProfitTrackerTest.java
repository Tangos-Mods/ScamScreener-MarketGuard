package eu.tango.scamscreener.marketguard.profittracker;

import eu.tango.scamscreener.marketguard.MarketGuardConfig;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;

class ProfitTrackerTest {

    @AfterEach
    void resetTracker() {
        ProfitTracker.resetForTests();
        MarketGuardConfig.setWarnOnUnmatchedProfitConfirmations(false);
    }

    @Test
    void bazaarProfitUsesTrackedPurchaseCost(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, "ENCHANTED_BREAD", "Enchanted Bread", 64, 12_800.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 64, 16_000.0
        );

        assertEquals(3_200.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void resetAllClearsRuntimeAndPersistedProfitData(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 1, 5_000.0
        );

        assertTrue(ProfitTracker.resetAll());
        assertEquals(0.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
        assertTrue(ProfitTrackerStore.load(storePath).profiles.isEmpty());
    }

    @Test
    void minionPayoutRecordsOnlyTheConfirmedHeldCoins(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberMinionPayoutForTests("orange", 12_345.0);

        assertFalse(ProfitTracker.tryHandleMinionPayout("orange", "You received 12,344 coins!"));
        assertTrue(ProfitTracker.tryHandleMinionPayout("orange", "You received 12,345 coins!"));
        assertEquals(12_345.0, ProfitTracker.getMinionAllTimeProfit("orange"));
        assertFalse(ProfitTracker.tryHandleMinionPayout("orange", "You received 12,345 coins!"));
    }

    @Test
    void personalAndCoopBankInterestAreCombined(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleInterest(
                "orange",
                "Since you've been away you earned 12,345 coins as interest in your personal bank account!"
        ));
        assertTrue(ProfitTracker.tryHandleInterest(
                "orange",
                "You have just received 6,789.5 coins as interest in your co-op bank account!"
        ));
        assertTrue(ProfitTracker.tryHandleInterest(
                "raspberry", "You have just received 12,345 coins as interest in your personal bank account!"
        ));
        assertEquals(12_345.0, ProfitTracker.getInterestAllTimeProfit("raspberry"));
        assertFalse(ProfitTracker.tryHandleInterest("orange", "You received 100 coins!"));
        assertEquals(19_134.5, ProfitTracker.getInterestAllTimeProfit("orange"));
    }

    @Test
    void allowanceMessagesAreTrackedSeparately(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleAllowance("orange", "ALLOWANCE! You earned 50,000 coins!"));
        assertFalse(ProfitTracker.tryHandleAllowance("orange", "You earned 50,000 coins!"));
        assertEquals(50_000.0, ProfitTracker.getAllowanceAllTimeProfit("orange"));
    }

    @Test
    void bazaarClaimUsesTheNetCoinsShownByHypixel(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, "IRON_INGOT", "Iron Ingot", 61_294, 245_176.0
        );

        assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                "orange",
                "[Bazaar] Claimed 291,269 coins from selling 61,294x Iron Ingot at 4.8 each!"
        ));
        assertEquals(46_093.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void bazaarClaimedSaleMessagesFromScreenshotsRecordBothExactPayouts(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, null, "Redstone Dust", 3_328, 20_000.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, null, "Refined Diamond", 7, 5_000_000.0
        );

        assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                "orange",
                "[Bazaar] Claimed 28,025 coins from selling 3,328x Redstone Dust at 8.5 each!"
        ));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                "orange",
                "[Bazaar] Claimed 5,543,990 coins from selling 7x Refined Diamond at 799,998 each!"
        ));

        assertEquals(552_015.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void bazaarBuyOrderSetupImmediatelyDeductsItsReservedCoins(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 71,680x Gold Ingot for 64,512 coins."
        ));
        assertEquals(-64_512.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 71,680x Gold Ingot worth 64,512 coins bought for 0.9 each!"
        ));
        assertEquals(-64_512.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                "orange",
                "[Bazaar] Claimed 71,680 coins from selling 71,680x Gold Ingot at 1 each!"
        ));
        assertEquals(7_168.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void cancelledBuyOrderCreditsItsRefundOnlyOnceAndKeepsItsClaimCost(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 60 coins from cancelling Buy Order!"
        ));
        assertEquals(-40.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 60 coins from cancelling Buy Order!"
        ));
        assertEquals(-40.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 4x Gold Ingot worth 40 coins bought for 10 each!"
        ));
        assertEquals(-40.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void cancelledBuyOrderCreditsAnUntrackedRefundAndRejectsOtherMessages(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 1,234.5 coins from cancelling Buy Order!"
        ));
        assertEquals(1_234.5, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertFalse(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 1,234.5 coins from cancelling Sell Offer!"
        ));
        assertFalse(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Refunded 1,234.5 coins from cancelling Buy Order!"
        ));
        assertEquals(1_234.5, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void partiallyClaimedBuyOrderDeductsItsCostOnlyOnce(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 4x Gold Ingot worth 40 coins bought for 10 each!"
        ));
        assertEquals(-100.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 6x Gold Ingot worth 60 coins bought for 10 each!"
        ));
        assertEquals(-100.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertEquals(-200.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void cancelledUnfilledBuyOrderIsForgottenSoTheNextIdenticalOrderIsDeductedAgain(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 100 coins from cancelling Buy Order!"
        ));
        assertEquals(0.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertEquals(-100.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 10x Gold Ingot worth 100 coins bought for 10 each!"
        ));
        assertEquals(-100.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void claimedThenCancelledBuyOrderIsForgottenSoLaterIdenticalOrdersAreDeducted(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 4x Gold Ingot worth 40 coins bought for 10 each!"
        ));
        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation(
                "orange",
                "[Bazaar] Cancelled! Refunded 60 coins from cancelling Buy Order!"
        ));
        assertEquals(-40.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertEquals(-140.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "Bazaar! Claimed 10x Gold Ingot worth 100 coins bought for 10 each!"
        ));
        assertEquals(-140.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                "orange",
                "[Bazaar] Buy Order Setup! 10x Gold Ingot for 100 coins."
        ));
        assertEquals(-240.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void everyBuyOrderSetupDeductsItsCostEvenWhileAnIdenticalOrderIsStillRemembered(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        // "Flip Order" closes the buy order without a claim message
        for (int flip = 0; flip < 3; flip++) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                    "orange",
                    "[Bazaar] Buy Order Setup! 64x Enchanted Diamond for 100,000 coins."
            ));
            assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                    "orange",
                    "[Bazaar] Claimed 110,000 coins from selling 64x Enchanted Diamond at 1,736.1 each!"
            ));
        }
        assertEquals(30_000.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void twoIdenticalOpenBuyOrdersAreBothDeducted(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        for (int order = 0; order < 2; order++) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup(
                    "orange",
                    "[Bazaar] Buy Order Setup! 71,680x Gold Ingot for 64,512 coins."
            ));
        }
        assertEquals(-129_024.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void cancellingTwoIdenticalBuyOrdersRefundsBoth(@TempDir Path tempDir) throws InterruptedException {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        for (String coins : new String[]{"100,000", "101,000"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup("orange", "[Bazaar] Buy Order Setup! 64x Enchanted Diamond for " + coins + " coins."));
            Thread.sleep(5); // the orders need different creation times
        }
        for (String coins : new String[]{"100,000", "101,000"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation("orange", "[Bazaar] Cancelled! Refunded " + coins + " coins from cancelling Buy Order!"));
        }
        assertEquals(0.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void claimIsBookedOnTheBuyOrderWithItsUnitPriceSoBothRefundsCount(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        for (String coins : new String[]{"7,168,000", "7,175,168"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup("orange", "[Bazaar] Buy Order Setup! 71,680x Enchanted Coal for " + coins + " coins."));
        }
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange",
                "[Bazaar] Claimed 35,840x Enchanted Coal worth 3,587,584 coins bought for 100.1 each!"
        ));
        for (String coins : new String[]{"3,587,584", "7,168,000"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation("orange", "[Bazaar] Cancelled! Refunded " + coins + " coins from cancelling Buy Order!"));
        }
        assertEquals(-3_587_584.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void claimIsBookedOnTheOldestOfTwoBuyOrdersWithTheSameUnitPrice(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup("orange", "[Bazaar] Buy Order Setup! 64x Enchanted Coal for 6,323.2 coins."));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy("orange", "[Bazaar] Claimed 42x Enchanted Coal worth 4,149.6 coins bought for 98.8 each!"));
        assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup("orange", "[Bazaar] Buy Order Setup! 64x Enchanted Coal for 6,323.2 coins."));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy("orange", "[Bazaar] Claimed 22x Enchanted Coal worth 2,173.6 coins bought for 98.8 each!"));

        assertEquals(List.of(64), ProfitTrackerStore.load(storePath).getProfile("orange").pendingBazaarOrders.stream().map(order -> order.quantity).toList());
    }

    @Test
    void refundOneCoinAboveTheRestDoesNotHideTheNextRefund(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        for (String order : new String[]{"31,854x Enchanted Coal for 3,137,619", "38,005x Enchanted Coal for 3,846,106"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderSetup("orange", "[Bazaar] Buy Order Setup! " + order + " coins."));
        }
        for (String claim : new String[]{"4,968x Enchanted Coal worth 489,348", "14,951x Enchanted Coal worth 1,472,674"}) {
            assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy("orange", "[Bazaar] Claimed " + claim + " coins bought for 98.5 each!"));
        }
        // whole coins: 1,175,597 are left of the first order
        for (String coins : new String[]{"1,175,598", "3,846,106"}) {
            assertTrue(ProfitTracker.tryHandleBazaarBuyOrderCancellation("orange", "[Bazaar] Cancelled! Refunded " + coins + " coins from cancelling Buy Order!"));
        }
        assertEquals(-1_962_021.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void flippedBuyOrderIsForgotten(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: 74ff3103-1a88-46d5-8841-1e2a6610d0eb");

        for (String message : new String[]{
                "[Bazaar] Buy Order Setup! 64x Coal for 640 coins.",
                "[Bazaar] Buy Order Setup! 64x Coal for 704 coins.",
                "[Bazaar] Buy Order Setup! 32x Coal for 960 coins.",
                "[Bazaar] Buy Order Setup! 64x Diamond for 6,400 coins.",
                "[Bazaar] Order Flipped! 64x Coal for 13.0 coins of total expected profit."
        }) {
            ClientReceiveMessageEvents.ALLOW_GAME.invoker().allowReceiveGameMessage(Component.literal(message), false);
        }

        ProfileProfitState profile = ProfitTrackerStore.load(storePath).getProfile("74ff3103-1a88-46d5-8841-1e2a6610d0eb");
        assertEquals(List.of(640.0, 960.0, 6_400.0), profile.pendingBazaarOrders.stream().map(order -> order.quotedTotalCoins).toList());
        assertEquals(-8_704.0, profile.bazaarAllTimeProfit);
    }

    @Test
    void bazaarInstantSellCreditsTheShownTotal(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, null, "Gold Ingot", 96, 7_680.0
        );

        assertTrue(ProfitTracker.tryHandleBazaarInstantTrade(
                "orange",
                "[Bazaar] Sold 96x Gold Ingot for 96.0 coins!",
                BazaarTradeKind.INSTANT_SELL
        ));

        assertEquals(-7_584.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void bazaarInstantBuyDeductsTheShownTotal(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarInstantTrade(
                "orange",
                "[Bazaar] Bought 1x Cobblestone for 2.6 coins!",
                BazaarTradeKind.INSTANT_BUY
        ));
        assertTrue(ProfitTracker.tryHandleBazaarInstantTrade(
                "orange",
                "[Bazaar] Bought 64x Cobblestone for 166.4 coins!",
                BazaarTradeKind.INSTANT_BUY
        ));

        assertEquals(-169.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void readsChatBeforeOtherModsRewriteIt(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: 74ff3103-1a88-46d5-8841-1e2a6610d0eb");

        // Fabric's order for one system message; SkyHanni's "Shorten Coin Amounts" rewrites it in MODIFY_GAME
        ClientReceiveMessageEvents.ALLOW_GAME.invoker().allowReceiveGameMessage(Component.literal(
                "[Bazaar] Claimed 24x Nessie Shard worth 4,848,000 coins bought for 202,000 each!"), false);
        ClientReceiveMessageEvents.GAME.invoker().onReceiveGameMessage(Component.literal(
                "[Bazaar] Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!"), false);

        assertEquals(-4_848_000.0, ProfitTracker.getBazaarAllTimeProfit("74ff3103-1a88-46d5-8841-1e2a6610d0eb"));
    }

    @Test
    void playerChatIsNotReadAsAnAuctionSale(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: 74ff3103-1a88-46d5-8841-1e2a6610d0eb");

        assertTrue(receiveChat("You purchased Hyperion for 1,000,000,000 coins!"));
        for (String sender : new String[]{"[123] [MVP+] Foo", "Party > [MVP+] Foo", "Guild > Foo [Member]", "Co-op > Foo", "From [MVP+] Foo"}) {
            assertTrue(receiveChat(sender + ": bought your Hyperion for 1 coins"));
        }
        assertEquals(0.0, ProfitTracker.getAuctionHouseAllTimeProfit("74ff3103-1a88-46d5-8841-1e2a6610d0eb"));

        assertTrue(receiveChat("You collected 1,090,000,000 coins from selling Hyperion to [VIP+] Foo in an auction!"));
        assertEquals(90_000_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("74ff3103-1a88-46d5-8841-1e2a6610d0eb"));
    }

    @Test
    void playerChatAfterABazaarClickIsNotReadAsAnOrder(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        String profileId = "74ff3103-1a88-46d5-8841-1e2a6610d0eb";
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: " + profileId);

        ProfitTracker.rememberBazaarClickForTests(profileId, BazaarTradeKind.BUY_ORDER, "COAL", "Coal", 64, 640.0);
        assertTrue(receiveChat("[Bazaar] Buy Order Setup! 64x Coal for 640 coins."));
        assertTrue(receiveChat("[123] [MVP+] Foo: order placed, wait for it"));
        assertEquals(1, ProfitTrackerStore.load(storePath).getProfile(profileId).pendingBazaarOrders.size());

        ProfitTracker.rememberBazaarClickForTests(profileId, BazaarTradeKind.SELL_ORDER, "COAL", "Coal", 64, 704.0);
        assertTrue(receiveChat("Party > [MVP+] Foo: I created a sell offer"));
        assertEquals(1, ProfitTrackerStore.load(storePath).getProfile(profileId).pendingBazaarOrders.size());
        assertTrue(receiveChat("[Bazaar] Sell Offer Setup! 64x Coal for 704 coins."));
        assertEquals(2, ProfitTrackerStore.load(storePath).getProfile(profileId).pendingBazaarOrders.size());
    }

    @Test
    void chatLineWithoutAReadableAmountIsSkipped(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: 74ff3103-1a88-46d5-8841-1e2a6610d0eb");

        assertTrue(receiveChat("ALLOWANCE! You earned , coins!"));
        assertTrue(receiveChat("ALLOWANCE! You earned 50,000 coins!"));

        assertEquals(50_000.0, ProfitTracker.getAllowanceAllTimeProfit("74ff3103-1a88-46d5-8841-1e2a6610d0eb"));
    }

    @Test
    void skyBlockWelcomeEnablesTheSessionUntilDisconnect() {
        assertTrue(ProfitTracker.tryStartSkyBlockSession("Welcome to Hypixel SkyBlock!"));
        assertTrue(ProfitTracker.isSkyBlockSessionActive());

        ProfitTracker.clearEphemeralState();

        assertFalse(ProfitTracker.isSkyBlockSessionActive());
    }

    @Test
    void untrackedBazaarSaleUsesZeroCostBasis(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 10, 900.0
        );

        assertEquals(900.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void untrackedBazaarClaimedSaleCreditsTheExactPayout(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        assertTrue(ProfitTracker.tryHandleBazaarClaimedSale(
                "orange",
                "[Bazaar] Claimed 46,787 coins from selling 5,560x Redstone Dust at 8.5 each!"
        ));

        assertEquals(46_787.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void bazaarBuyOrderCreatesAPersistentPurchaseLot(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.rememberBazaarOrder(
                "orange", BazaarTradeKind.BUY_ORDER, "ENCHANTED_BREAD", "Enchanted Bread", 64, 12_800.0
        );

        assertTrue(ProfitTracker.tryHandleBazaarOrderFill(
                "orange", "Your Buy Order for 64x Enchanted Bread was completely filled!"
        ));
        assertTrue(ProfitTracker.tryHandleBazaarClaimedBuy(
                "orange", "Bazaar! Claimed 64x Enchanted Bread worth 12,800 coins bought for 200 each!"
        ));
        assertEquals(-12_800.0, ProfitTracker.getBazaarAllTimeProfit("orange"));

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 64, 16_000.0
        );
        assertEquals(3_200.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
    }

    @Test
    void claimAllCoinsIsCountedOncePerSaleLine(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        String profileId = "74ff3103-1a88-46d5-8841-1e2a6610d0eb";
        ProfileResolver.handleSystemMessage("Profile ID: " + profileId);
        ProfitTracker.rememberBazaarOrder(profileId, BazaarTradeKind.SELL_ORDER, "FUEL_CANISTER", "Fuel Canister", 2, 745_726.0);
        ProfitTracker.rememberBazaarOrder(profileId, BazaarTradeKind.SELL_ORDER, "BOOSTER_COOKIE", "Booster Cookie", 6, 77_549_982.0);

        receiveChat("§6[Bazaar] §eYour §6Sell Offer §efor §a2§7x §9Fuel Canister §ewas filled!");
        receiveChat("§6[Bazaar] §eYour §6Sell Offer §efor §a6§7x §6Booster Cookie §ewas filled!");
        receiveChat("[Bazaar] Claiming orders...");
        receiveChat("[Bazaar] Claimed 738,269 coins from selling 2x Fuel Canister at 372,863 each!");
        receiveChat("[Bazaar] Claimed 76,774,482 coins from selling 6x Booster Cookie at 12,924,997 each!");

        assertEquals(77_512_751.0, ProfitTracker.getBazaarAllTimeProfit(profileId));
    }

    @Test
    void filledSellOfferIsMarkedAsFilled(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        String profileId = "74ff3103-1a88-46d5-8841-1e2a6610d0eb";
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.initialize();
        ProfileResolver.handleSystemMessage("Profile ID: " + profileId);
        ProfitTracker.rememberBazaarOrder(profileId, BazaarTradeKind.SELL_ORDER, "BOOSTER_COOKIE", "Booster Cookie", 5, 64_624_985.0);

        assertTrue(receiveChat("§6[Bazaar] §eYour §6Sell Offer §efor §a5§7x §6Booster Cookie §ewas filled!"));

        assertTrue(ProfitTrackerStore.load(storePath).getProfile(profileId).pendingBazaarOrders.getFirst().filled);
    }

    @Test
    void doesNotWarnAboutAFilledOfferThatIsNotRemembered(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        MarketGuardConfig.setWarnOnUnmatchedProfitConfirmations(true);
        Minecraft client = mock(Minecraft.class);
        try (MockedStatic<Minecraft> minecraft = mockStatic(Minecraft.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);

            assertTrue(ProfitTracker.tryHandleBazaarOrderFill("orange", "[Bazaar] Your Sell Offer for 5,760x Jungle Log was filled!"));
        }
        verifyNoInteractions(client);
    }

    @Test
    void readsEachBazaarOrderSlotBeforeItsClaim() {
        ProfitTracker.BazaarOrderSlot order = ProfitTracker.parseBazaarOrderSlot(
                "SELL Redstone Dust",
                List.of(
                        "Offer amount: 71,680x",
                        "Filled: 17.8k/71.7k (24.8%)",
                        "Price per unit: 8.5 coins"
                )
        );

        assertEquals(BazaarTradeKind.SELL_ORDER, order.kind());
        assertEquals("Redstone Dust", order.itemName());
        assertEquals(71_680, order.offerAmount());
        assertEquals(17_800, order.filledAmount());
        assertEquals(8.5, order.unitPrice());
    }

    @Test
    void auctionProfitUsesPurchaseAndSalePrices(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberAuctionPurchaseForTests("orange", "FANCY_LEGGINGS", "Fancy Leggings", 750_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased Fancy Leggings for 750,000 coins!"));
        assertEquals(0.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));

        ProfitTracker.rememberAuctionListingForTests("orange", "FANCY_LEGGINGS", "Fancy Leggings", 950_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionSale("orange", "You collected 950,000 coins from selling Fancy Leggings in an auction!"));
        assertEquals(200_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));
    }

    @Test
    void auctionCollectedSaleMessageRecordsTheExactPayout(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberAuctionPurchaseForTests(
                "orange", "EASTER_EGG_MINION_SKIN", "Easter Egg Minion Skin", 250_000.0
        );
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased Easter Egg Minion Skin for 250,000 coins!"));
        ProfitTracker.rememberAuctionListingForTests(
                "orange", "EASTER_EGG_MINION_SKIN", "Easter Egg Minion Skin", 300_000.0
        );

        assertTrue(ProfitTracker.tryHandleAuctionSale(
                "orange",
                "You collected 300,000 coins from selling Easter Egg Minion Skin in an auction!"
        ));
        assertEquals(50_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));
    }

    @Test
    void petLevelledToOneHundredStillMatchesItsPurchase(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberAuctionPurchaseForTests("orange", "GRIFFIN;4", "[Lvl 1] Griffin", 10_000_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased [Lvl 1] Griffin for 10,000,000 coins!"));
        ProfitTracker.rememberAuctionListingForTests("orange", "GRIFFIN;4+100", "[Lvl 100] Griffin", 15_000_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionSale(
                "orange",
                "You collected 14,850,000 coins from selling [Lvl 100] Griffin to [VIP+] Foo in an auction!"
        ));

        assertEquals(4_850_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));
    }

    @Test
    void maxLevelPetIsMatchedWithItsOwnPurchaseBeforeALowLevelOne(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberAuctionPurchaseForTests("orange", "GRIFFIN;4", "[Lvl 1] Griffin", 10_000_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased [Lvl 1] Griffin for 10,000,000 coins!"));
        ProfitTracker.rememberAuctionPurchaseForTests("orange", "GRIFFIN;4+100", "[Lvl 100] Griffin", 14_000_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased [Lvl 100] Griffin for 14,000,000 coins!"));
        ProfitTracker.rememberAuctionListingForTests("orange", "GRIFFIN;4+100", "[Lvl 100] Griffin", 15_000_000.0);
        assertTrue(ProfitTracker.tryHandleAuctionSale("orange", "You collected 15,000,000 coins from selling [Lvl 100] Griffin to [VIP+] Foo in an auction!"));

        assertEquals(1_000_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));
    }

    @Test
    void auctionCollectedSaleMessageAllowsTheOptionalBuyer(@TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.rememberAuctionPurchaseForTests(
                "orange", "EASTER_EGG_MINION_SKIN", "Easter Egg Minion Skin", 250_000.0
        );
        assertTrue(ProfitTracker.tryHandleAuctionPurchase("orange", "You purchased Easter Egg Minion Skin for 250,000 coins!"));
        ProfitTracker.rememberAuctionListingForTests(
                "orange", "EASTER_EGG_MINION_SKIN", "Easter Egg Minion Skin", 300_000.0
        );

        assertTrue(ProfitTracker.tryHandleAuctionSale(
                "orange",
                "You collected 300,000 coins from selling Easter Egg Minion Skin to [VIP+] Glamourian in an auction!"
        ));
        assertEquals(50_000.0, ProfitTracker.getAuctionHouseAllTimeProfit("orange"));
    }

    @Test
    void keepsProfitsSeparateForEachProfile(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, "ENCHANTED_BREAD", "Enchanted Bread", 10, 900.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 10, 1_000.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "raspberry", BazaarTradeKind.INSTANT_BUY, "ENCHANTED_BREAD", "Enchanted Bread", 10, 900.0
        );

        assertEquals(100.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
        assertEquals(-900.0, ProfitTracker.getBazaarAllTimeProfit("raspberry"));

        ProfitTrackerState loaded = ProfitTrackerStore.load(storePath);
        assertEquals(100.0, loaded.getProfile("orange").bazaarAllTimeProfit);
        assertEquals(-900.0, loaded.getProfile("raspberry").bazaarAllTimeProfit);
    }

    @Test
    void bazaarTradesAreRecordedAsPlainCashFlowWithoutPurchaseLots(@TempDir Path tempDir) {
        Path storePath = tempDir.resolve("profit_tracker.json");
        ProfitTracker.setStorePathForTests(storePath);
        ProfitTracker.setStateForTests(new ProfitTrackerState());

        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_BUY, "ENCHANTED_BREAD", "Enchanted Bread", 64, 12_800.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 10, 3_000.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, "ENCHANTED_BREAD", "Enchanted Bread", 20, 6_000.0
        );
        ProfitTracker.recordBazaarInstantTrade(
                "orange", BazaarTradeKind.INSTANT_SELL, null, "Iron Ingot", 5, 50.0
        );

        assertEquals(-3_750.0, ProfitTracker.getBazaarAllTimeProfit("orange"));
        assertTrue(ProfitTrackerStore.load(storePath).getProfile("orange").trackedBazaarPositions.isEmpty());
    }

    private static boolean receiveChat(String line) {
        return ClientReceiveMessageEvents.ALLOW_GAME.invoker().allowReceiveGameMessage(Component.literal(line), false);
    }
}
