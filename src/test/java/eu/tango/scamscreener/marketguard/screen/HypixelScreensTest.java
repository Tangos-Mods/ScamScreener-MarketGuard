package eu.tango.scamscreener.marketguard.screen;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class HypixelScreensTest {

    @Test
    void resolvesTradePartnerFromHypixelTradeTitle() {
        assertEquals("Jbkid", HypixelScreens.tradePartner("You                  Jbkid"));
        assertEquals("Jbkid", HypixelScreens.tradePartner("You Jbkid"));
    }

    @Test
    void restoresLongTradeNamesFromTheRecentTradeMessage() {
        HypixelScreens.rememberTradePartner("You have sent a trade request to SixTheRaccoon.");
        assertEquals("SixTheRaccoon", HypixelScreens.tradePartner("You                  SixTheRacc"));
    }

    @Test
    void ignoresNonTradeAndInvalidTradeTitles() {
        assertNull(HypixelScreens.tradePartner("Trade"));
        assertNull(HypixelScreens.tradePartner("You"));
        assertNull(HypixelScreens.tradePartner("You Jb"));
        assertNull(HypixelScreens.tradePartner("You Jbkid Extra"));
    }

    @Test
    void readsSellerFromBinAuctionLore() {
        assertEquals("Pankraz01", HypixelScreens.auctionSeller(List.of(
                Component.literal(""),
                Component.literal("Seller: Pankraz01"),
                Component.literal("Buy it now: 12,000 coins")
        )));
    }

    @Test
    void readsSellerWithRankTagAndDigits() {
        assertEquals("Tango_123", HypixelScreens.auctionSeller(List.of(Component.literal("Seller: [MVP+] Tango_123"))));
        assertEquals("xX_Sam_Xx", HypixelScreens.auctionSeller(List.of(Component.literal("Seller: [MVP++] xX_Sam_Xx"))));
        assertEquals("Creator1", HypixelScreens.auctionSeller(List.of(Component.literal("Seller: [YOUTUBE] Creator1"))));
    }

    @Test
    void readsProfileOwnerFromBothPossessiveForms() {
        assertEquals("Pankraz01", HypixelScreens.profilePlayer("Pankraz01's Profile"));
        assertEquals("Chris", HypixelScreens.profilePlayer("Chris' Profile"));
        assertEquals("Sam_1234", HypixelScreens.profilePlayer("  Sam_1234's Profile "));
        assertNull(HypixelScreens.profilePlayer("Profile"));
    }

    @Test
    void tradeTitleToleratesSurroundingWhitespaceAndDigits() {
        assertEquals("Tango_123", HypixelScreens.tradePartner("You                  Tango_123 "));
        assertEquals("Tango_123", HypixelScreens.tradePartner(" You Tango_123"));
    }

    @Test
    void ignoresNonPlayerSellerValues() {
        assertNull(HypixelScreens.auctionSeller(List.of(Component.literal("Seller: Auction House"))));
    }

    @Test
    void keepsAShortTradeNameWhenAnotherPlayerWithTheSamePrefixSentTheLastRequest() {
        HypixelScreens.rememberTradePartner("§bDreamXD §ahas sent you a trade request. §bClick here §ato accept!");
        assertEquals("Dream", HypixelScreens.tradePartner("You                  Dream"));
    }

    @Test
    void restoresLongTradeNamesFromAnIncomingRequest() {
        HypixelScreens.rememberTradePartner("§bLongTestName_2 §ahas sent you a trade request. §bClick here §ato accept!");
        assertEquals("LongTestName_2", HypixelScreens.tradePartner("You                  LongTestNa"));
    }

    @Test
    void keepsTheTradePartnerWhenSomebodyElseAsksInTheMeantime() {
        HypixelScreens.rememberTradePartner("You have sent a trade request to PatientPartner.");
        HypixelScreens.rememberTradePartner("§bSomebodyElse §ahas sent you a trade request. §bClick here §ato accept!");
        assertEquals("PatientPartner", HypixelScreens.tradePartner("You                  PatientPar"));
    }

    @Test
    void takesTheNewestRequestWhenTwoNamesStartTheSame() {
        HypixelScreens.rememberTradePartner("§bSameStart_ §ahas sent you a trade request. §bClick here §ato accept!");
        HypixelScreens.rememberTradePartner("§bSameStart_2 §ahas sent you a trade request. §bClick here §ato accept!");
        assertEquals("SameStart_2", HypixelScreens.tradePartner("You                  SameStart_"));

        HypixelScreens.rememberTradePartner("You have sent a trade request to SameStart_.");
        assertEquals("SameStart_", HypixelScreens.tradePartner("You                  SameStart_"));
    }
}
