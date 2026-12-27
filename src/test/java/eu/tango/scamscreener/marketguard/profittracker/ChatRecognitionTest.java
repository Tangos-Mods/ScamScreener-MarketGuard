package eu.tango.scamscreener.marketguard.profittracker;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatRecognitionTest {
    private static final String PROFILE = "orange";

    @AfterEach
    void resetTracker() {
        ProfitTracker.resetForTests();
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvFileSource(resources = "/hypixel-chat-lines.txt", delimiterString = "=>")
    void recognizesHypixelChatLines(String rule, String line, @TempDir Path tempDir) {
        ProfitTracker.setStorePathForTests(tempDir.resolve("profit_tracker.json"));
        ProfitTracker.setStateForTests(new ProfitTrackerState());
        ProfitTracker.rememberMinionPayoutForTests(PROFILE, 5_450.2);

        assertEquals(rule, recognizedRule(ProfitTracker.plainText(line)));
    }

    private static String recognizedRule(String message) {
        if (ProfitTracker.tryStartSkyBlockSession(message)) return "SKYBLOCK_WELCOME";
        if (ProfitTracker.tryHandleAuctionPurchase(PROFILE, message)) return "AUCTION_PURCHASE";
        if (ProfitTracker.tryHandleAuctionSale(PROFILE, message)) return "AUCTION_SALE";
        if (ProfitTracker.tryHandleMinionPayout(PROFILE, message)) return "MINION_PAYOUT";
        if (ProfitTracker.tryHandleInterest(PROFILE, message)) return "INTEREST";
        if (ProfitTracker.tryHandleAllowance(PROFILE, message)) return "ALLOWANCE";
        if (ProfitTracker.tryHandleBazaarBuyOrderSetup(PROFILE, message)) return "BUY_ORDER_SETUP";
        if (ProfitTracker.tryHandleBazaarBuyOrderCancellation(PROFILE, message)) return "BUY_ORDER_CANCELLED";
        if (ProfitTracker.tryHandleBazaarOrderFlip(PROFILE, message)) return "ORDER_FLIPPED";
        if (ProfitTracker.tryHandleBazaarInstantTrade(PROFILE, message, BazaarTradeKind.INSTANT_BUY)) return "INSTANT_BUY";
        if (ProfitTracker.tryHandleBazaarInstantTrade(PROFILE, message, BazaarTradeKind.INSTANT_SELL)) return "INSTANT_SELL";
        if (ProfitTracker.tryHandleBazaarClaimedBuy(PROFILE, message)) return "CLAIMED_BUY";
        if (ProfitTracker.tryHandleBazaarClaimedSale(PROFILE, message)) return "CLAIMED_SALE";
        if (ProfitTracker.tryHandleBazaarOrderFill(PROFILE, message)) return "ORDER_FILLED";
        if (ProfitTracker.tryHandleBazaarOrderCreationFromMessage(PROFILE, message)) return "ORDER_CREATED";
        return "IGNORED";
    }
}
