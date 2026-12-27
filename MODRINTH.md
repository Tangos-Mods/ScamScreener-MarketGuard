# MarketGuard 27.1

MarketGuard now runs on Minecraft 26.4.

## Added

- Support for Minecraft 26.4 and 26.4.1.

## Improved

- Version numbers now follow year and patch: `27.1` is the release after `1.5.1`.
- Price updates are downloaded compressed and use less data.

## Fixed

- The Profit Tracker no longer covers buttons in the settings, the HUD editor and other menus, and it disappears when you switch to another Hypixel game.
- Profit Tracker: repeated and cancelled Buy Orders, bank interest while you are online, pets levelled to 100 and purchases confirmed through a price warning are now counted correctly. It also works when another mod shortens coin amounts in chat.
- Prices keep updating after a connection problem. Before, they could stay outdated until you restarted the game.
- Clicking fast no longer skips one step of the price protection.
- `/marketguard playerhud <player>` shows its card again.
- Trade Check shows changes to your blacklist the next time it opens. Before, it could take a minute.
- Trade Check no longer says "Not on your blacklist" when the player could not be looked up.
- The Player HUD profiles `Profile` and `All` mark player data as outdated when the server cannot be reached.
- The blacklist warning in the auction house now says that it is about the seller of the cheapest BIN.
- The cheapest stack of an item is now recognised as the cheapest BIN.
- Trade Check knows the full name of a player who sent you a trade request, even when the trade window cuts it off.
- Items that come in several colours or types, such as wool or Cocoa Beans, can be put up for auction. MarketGuard used to stop that. Trades with them now show a value.
- HUD editor: changing the preset no longer duplicates rows.
- The reset buttons in the settings keep their original defaults after `/marketguard reload`.
