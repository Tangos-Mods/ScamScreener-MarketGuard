## Unreleased

## Fixed

- Keep the full name of the trade partner when another player sends a request in the meantime, and when the trade window opens more than 30 seconds after the request.
- Do not warn about a filled Bazaar offer that the Profit Tracker does not remember. The line books no coins, so `Warn about unmatched profit confirmations` is only about auction sales now.

## 27.1

Minecraft 26.4 support. Player-facing notes live in `MODRINTH.md`.

## Added

- Add support for Minecraft 26.4.x (Stonecutter target `26.4.1`, `mod.mc_dep=>=26.4- <26.5-`).

## Changed

- Version numbers now follow `<year>.<patch>`, starting with `27.1`, the release after `1.5.1`.
- Load Tango's HudLib from Modrinth Maven (`maven.modrinth:dynamic-hudlib:27.1+<mc>`) instead of a neighbouring `TangosHudLib` checkout. It is still embedded as Jar-in-Jar.
- Render code follows the 26.4 signatures: `extractRenderState`, `extractWidgetRenderState` and `extractContent` no longer receive the mouse position and partial tick. `FormattedText.visit` takes a value for overlong texts.
- Replace the `>=26.2` screen branches with one Stonecutter string replacement for `client.gui.setScreen`.
- Update Fabric API to 0.155.5+26.1.2, 0.161.2+26.2, 0.170.0+26.3 and 0.170.1+26.4.1, and the bundled MidnightLib to 1.10.1 (`deps.midnightlib` per target).
- Update Loom to 1.20.2, Stonecutter to 0.9.8, mod-publish-plugin to 2.2.1 and Gradle to 9.9.4. The Gradle daemon runs on Java 25 (`gradle/gradle-daemon-jvm.properties`), which Loom requires.
- Request the price snapshots with `Accept-Encoding: gzip`. With 6,000 Lowest BIN and 1,500 Bazaar entries a refresh drops from 1.35 MB to 0.40 MB.
- `ProfitTrackerStore` drops unfilled sell offers after 14 days, like the other tracked entries. Cancelled offers stayed forever and slowed down every save (22 ms -> 5.6 ms after 60 days with 100 cancelled offers a day). Buy orders and filled offers are kept, because a late claim still needs them.
- Log price lookups in debug mode only for the clicked or viewed auction. HUD lookups wrote about 600 lines per second.
- Bazaar and Lowest BIN snapshots share one download in `SnapshotCache`, and the six HUDs build their rows through `HudCustomization.content`.
- Remove the unused lower warning level of `MarketRiskEvaluator`, unread record fields, test-only methods and the empty access widener.

## Fixed

- Keep ingame HUDs hidden while a menu is open. HudLib draws above every screen, so the Profit Tracker covered the buttons of the settings, the HUD editor and the reset confirmation.
- Give up a price download that stalls after the response headers (30 s, player requests 20 s). `HttpRequest.timeout` only covers the headers, so a dead connection blocked every further refresh until the game was restarted. The API clients use HTTP/1.1 now, because all requests share one connection with HTTP/2 and would keep using the dead one.
- Count the `PICKUP_ALL` of a fast double click no longer as a separate click. The protection gave way after three clicks instead of four.
- Show the card of `/marketguard playerhud` with the default screens. The Player HUD no longer has an `Ingame` toggle, because outside of containers only the command fills the card.
- Rebuild the row lists of the HUD editor after a preset change. Dragging a stale row duplicated it.
- Draw the drop frame in the HUD editor at the size of its list.
- Read the local ScamScreener blacklist when a cached player is shown instead of keeping the result for 60 seconds.
- Show the ScamScreener row only for players with a known UUID. Trade Check said `Not on your blacklist` when the player could not be looked up.
- Show `Data may be outdated` (presets `profile` and `all`) when the API could not be reached for the refresh of a cached player.
- Read price fields that the API sends as `null` like missing ones. An item without `avg7d` and `avg30d` made the lookup throw, and HudLib then switched the price HUD off until the game was restarted.
- Recognise the cheapest BIN for stacks whose unit price is rounded.
- Accept item ids with a variant, such as `INK_SACK:3` (Cocoa Beans) or `WOOL:14`. They counted as vanilla ids, so creating a BIN for such an item was cancelled with `Could not read Skyblock ID`, and Trade Guard had no price for it.
- Keep the shipped defaults for the reset buttons in the settings after `/marketguard reload`.
- Say in the blacklist warning that it is about the seller of the cheapest BIN, not of the opened auction.
- Do not complete a trade partner name shorter than 10 characters. The cut-off names seen so far are 10 characters long.
- Read the partner name from incoming trade requests. The expected text did not match the line that Hypixel sends.
- Do not request a player from the API while the Player HUD is switched off for the opened screen.
- Profit Tracker:
  - Deduct the cost of every Buy Order setup. It was skipped while an older order with the same item and quantity was still remembered, for example after `Flip Order`. A refund now belongs to the cheapest order it fits, so cancelling two identical orders refunds both.
  - Book a claim on the Buy Order whose unit price is closest, not on the oldest one of the item. With two open orders at different prices, the refund of a cancelled one could be skipped.
  - Skip a refund only when an order was already refunded with the same amount. With amounts rounded to whole coins, a refund could end up on the wrong order, and the refund of that order was then skipped.
  - Forget a Buy Order after `Flip Order`. Each flip left an entry in the profit file for good, which slowed down every save.
  - Read only complete Hypixel lines from the chat, and skip a line that cannot be read.
  - Recognise the `was filled!` line, which Hypixel sends with colour codes, so filled sell offers are kept for a late claim.
  - Count `Claim All Coins` only from the chat, where Hypixel sends one line per sale. The click was booked as well and could count a sale twice.
  - Count personal bank interest that is paid while the player is online.
  - Read chat in `ALLOW_GAME`, before other mods can shorten the coin amounts.
  - Match a pet bought below level 100 with its sale at level 100.
  - Remember a purchase or listing that is confirmed through the price warning.
  - End the SkyBlock session when `/locraw` reports another Hypixel game, so the HUD disappears there.

## 1.5.1

Dependency maintenance release. Player-facing notes live in `MODRINTH.md`.

## Changed

- Update Lombok to 1.18.48 (`deps.lombok`). 1.18.38 only declared support up to JDK 24 while the toolchain runs on JDK 25.
- Update the bundled `org.xerial:sqlite-jdbc` from 3.46.1.0 to 3.53.4.0.
- Update the bundled MidnightLib from 1.9.3 to 1.10.0 for all three targets.
- Raise `deps.fabric_loader` to 0.20.1. The property feeds `"fabricloader": ">=${loader_version}"` in `fabric.mod.json`, so this also raises the loader floor for players.
- Update Fabric API to 0.155.3+26.1.2, 0.161.0+26.2 and 0.165.0+26.3.

## 1.5.0

First stable release of the 1.5.0 line; the beta sections below list everything that changed since 1.4.0. Player-facing notes live in `MODRINTH.md`.

## Added

- Add support for Minecraft 26.3.x.
- Add a `Market price basis` setting under `Protection` (`MarketGuardConfig.marketPriceBasis`, enum `ReferencePriceBasis`: `LOWEST_BIN` default, `MEDIAN`, `FAVOURABLE`); the Auction Price HUD and the over-/underbidding checks resolve the reference through `AuctionReferencePrice.purchaseReference(basis)` / `listingReference(basis)`, so the HUD shows the same price and percentage the warning uses. The HUD labels the row by what it shows (`Lowest BIN: X`, `Median: ~X`, `Market: ~X`), names it in the verdict (`25% above Lowest BIN - overpriced`), never softens a verdict against a Lowest BIN, and when the reference is low quality appends the disagreeing signal (`(avg X)` behind a Lowest BIN, `(BIN X)` behind a median) or `(few sales)`.
- Add an `Update notifications` setting under `General` that controls the Modrinth update message on join.
- Expose a `marketguard-api` Fabric entrypoint. `MarketGuardApi` is now an interface implemented by `MarketGuardApiEntrypoint`, so other mods can discover it with `FabricLoader.getEntrypoints` and share MarketGuard's Lowest BIN, Bazaar and Player API requests instead of sending their own.
- Add `MarketGuardSettingsApi` so companion mods such as PackCore can read and toggle update notifications during modpack setup.

## Changed

- Publish as a stable release instead of a beta.
- Replace the static `MarketGuardApi.lookupCached...`/`request...` methods with the entrypoint instance methods of the same name.
- Rewrite the Auction Price HUD lines: the item name in its rarity colour, grey labels with coloured values — `Auction: ` + gold price, `Market: ` + white `~X` (plus a yellow `(few sales)` for a single-signal reference or `(volatile)` when the signals disagree) — and one `advice` verdict line driven by the configured over-/underbidding thresholds (`Roughly ...` and never red for low-quality references; disabled thresholds fall back to the defaults; an auction at or below the API's Lowest BIN is `Cheapest BIN right now[, N% below/above market]` in green regardless of reference quality, or red `Cheapest BIN, but N% above market - overpriced` when a reliable reference puts it over the overbidding threshold) with the coin difference appended in grey (`... (+390k coins)`, omitted at exactly the market price). The separate `difference` row is gone (`normalizeRows` drops it from saved layouts; `LEGACY_AUCTION_PRICE_HUD_ROWS` and `AUCTION_PRICE_HUD_ROW_IDS` with it). Price-trend and resale warnings only when `MarketRiskEvaluator` reports high risk.
- Rewrite the Player HUD lines and presets: `trade` = name, `Never seen before` / `Seen once` / `Seen N times`, blacklist status (`ON YOUR BLACKLIST - be careful` / `Not on your blacklist`, only while ScamScreener is installed; `profile`/`all` show `ScamScreener not installed` otherwise) + status line only when the player or their SkyBlock profile cannot be resolved (`ok`/`partial` produce no line); `compact` adds `wealth` and `profile_value`; `partial` no longer produces a line; rows `finance_status`, `finance_history` and `unavailable` were removed (dropped from existing configs by `normalizeRows`); `data` shows `Updated HH:mm` or `Data may be outdated`.
- Remove the Minion production forecast (`Observation`/`Forecast`, rows `forecast`/`forecast_status`, the `marketguard.hud.minion.forecast.*` keys, `BazaarProfit.valueDelta`); the Minion HUD shows `Held coins: X` and `Storage sells for: X`, the Forge HUD `Forge items sell for: X` (`+` when stacks are unpriced), plus the unpriced-stack count (hidden while no price is known yet).
- Rename the HUD editor row labels to plain terms in both languages and add the missing `marketguard.hud.row.volatility`/`liquidity` labels (the editor showed the raw keys); editor previews use the same number format as the real lines.
- `PlayerHud` reads `MarketGuardConfig.playerHudPreset` directly; the mirrored `PlayerHud.Preset` enum, `setPreset` and the `writeChanges` hook are gone, so `/mg reload` applies a changed preset immediately.
- Default HUD screen and row lists live once as `MarketGuardConfig.DEFAULT_*` constants; `HudCustomization` and `normalizeValues` use them.
- `MarketGuardConfig.save()` and `ProfitTrackerHud.setDisplayEnabled()` are `void`; MidnightLib never reports write failures, so the unreachable rollback branches were removed.
- Add `HudScreenGroup.key()` for the config key of a screen group.
- `VisibleProfileValue.estimate(knownFinance, items, lookup)` replaces the always-null `purse` parameter and the unused balance counters.
- Command feedback names `scamscreener_marketguard/config.json`; `formatPrice` takes a `long`.

## Fixed

- Read the BIN purchase price from the auction item instead of the `Buy Item Right Now` button, restoring overbidding protection for purchases.
- Keep overbidding and underbidding checks running when `AuctionReferencePrice` is low quality: a purchase is compared against the highest of the Lowest BIN / 7-day / 30-day signals and a listing against the lowest (`purchaseReference()` / `listingReference()`), so a price that at least one signal supports is never blocked (a 170k listing of an item whose Lowest BIN is 170k but whose averages are 1.4M/2.1M passes; a 60k purchase of an item whose signals are 3k/5k/8k is blocked). Agreeing signals keep the median; the HUD keeps showing the median.
- Scale the reference price to the auction's stack size (`SkyBlockItemUtil.getStackCount`: stack count or Hypixel's `47x` name prefix) in the protection checks and the Auction Price HUD; the API's Lowest BIN and averages are per unit, so a `47x Shiny Orb` stack at 400k was compared against the price of a single orb (`3918% above market`). For stacks the HUD appends the per-item price in grey to the auction and reference rows (`(8,511 each)`). `LowestBinData.LookupResult` gains `lowestBinCount` (the API's new `count` field, 1 when absent; the old 6-argument constructor delegates), and when the cheapest per-unit listing is a stack the HUD names it: `Lowest BIN: 64x for 300,000 coins (4,688 each)`.
- Price level-100 pets against their own `TYPE;TIER+100` reference and use the API's 0-based pet tiers (`COMMON` was mapped to the `UNCOMMON` key, `UNCOMMON` had no key at all).
- Stop multiplying Bazaar instant buy/sell chat totals by the quantity again in the Profit Tracker.
- Keep a partially claimed Bazaar buy order pending until it is fully claimed, and drop a cancelled unfilled order instead of letting it suppress the cost of the next identical order.
- Write `profit_tracker.json` to a temp file and move it atomically, so a crash mid-save no longer wipes the all-time profits.
- Use the non-notifying Lowest BIN lookup in the Trade Guard and in `MarketGuardApi.lookupCachedLowestBin`, so unrelated auctioneers no longer trigger blacklist chat notices.
- Send Player API requests through `HttpClient` (hostname verification, chunked decoding) instead of a hand-rolled TLS socket.
- Keep the stale warning in the Player HUD `data` row (`Data may be outdated`) and surface failed finance requests as `Finance data unavailable` instead of claiming finance-based values.
- Only announce a Modrinth update when the listed release is actually newer than the installed version.
- Use `Locale.ROOT` for HUD screen keys so HUDs stay visible on Turkish/Azeri system locales.
- Keep Player HUD rows of other presets when reordering rows in the editor.
- Preserve an empty HUD screen list (HUD disabled everywhere) across restarts instead of restoring the defaults.
- Recognise the Player HUD target more robustly: `Seller: [MVP+] Name` lore lines with a rank tag, `Name' Profile` titles, surrounding whitespace, and trade titles whose partner name Hypixel cut off (completed from the tab list when unambiguous). Unrecognised `Seller:` lines and `You ...` titles are logged with `/mg debug`.

## Performance

- Scrape container slots for the Trade Guard, Minion, Forge and Auction Price HUDs once per client tick (`AbstractContainerScreen.tick`) instead of once per rendered frame, and skip the BIN item-slot work while the slot's stack instance is unchanged.
- Resolve Bazaar/Lowest BIN item ids by display name through a per-snapshot name index instead of scanning every product with a regex on each lookup; `LowestBinData.lookupPriceData` resolves the product once per lookup instead of four times.
- Record lobby encounters off the render thread and skip the SQLite round-trip when the /locraw response reports the same lobby with no new players (previously every 10 s response opened a connection and ran one INSERT per tab-list entry on the render thread).
- Record Bazaar profit as plain cash flow; the sell-side FIFO lot matching never changed the number and is gone, and buys no longer accumulate `TrackedBazaarPosition` entries.
- Drop tracked auction positions, Bazaar positions and pending auction listings older than 14 days on load and save so the store no longer grows without bound.
- The Profit Tracker widget skips the scoreboard profile lookup while the HUD is disabled, outside SkyBlock or without a player.
- Finance data flagged `stale` by the server is displayed as such but no longer re-requested before the cache TTL expires.

## Removed

- The synchronous snapshot fetch path (`SnapshotCache.getSnapshot`, `SyncFetcher`, `LowestBinData.getLowestBin`, `BazaarData.getProduct`) and the two `live-api` tests that were its only users.
- Dead code: `PlayerFinanceData` fields never read (`donatedIds`, `specialIds`, `fetchedAt`, profile `name`/`selected`), `HudCustomization.toggleRow`/`moveRow`/`moveRowTo`/`visibilityLabel`, `TradeGuardHud.Offer.empty`, `ProfitTracker.confirmBazaarFill` and the no-arg profit getters, `ProfitTrackerStore` path-less overloads, `MarketGuard.id`, the `ModrinthUpdateChecker` copy of `currentVersion`, `AuctionSlots.CREATE_BIN_CONFIRM` and the unused `AuctionSlots.ITEM_PRICE` name pattern, `AuctionInventory.MAIN_COOP`, the `exceedsAbsoluteThreshold` wrappers, the mixin's `BYPASS_TITLE`/`AtomicInteger` bypass bookkeeping and `shouldTriggerBlacklistCheckOnOpen`, unused Stonecutter swaps/constants and duplicated `processResources` inputs.
- Lang keys left without users (after the HUD rewrite): `marketguard.hud.row.title`, `marketguard.hud.scamscreener.installed`, `marketguard.hud.rows`, `marketguard.hud.rows.drag`, `marketguard.hud.visible`, `marketguard.hud.hidden`, `marketguard.midnightconfig.playerHudPreset` (+ `.tooltip`).

## 1.5.0-beta.3

## Added

- Add observed Minion production forecasts using current Bazaar instant-sell prices.
- Add auction price volatility and Bazaar liquidity warnings.
- Add an item-side Trade Guard for the Hypixel trade screen with conservative warning suppression when prices are missing, stale, or low confidence.
- Add known profile-value, skill, finance, and Museum context through the normalized ScamScreener API finance contract.

## Fixed

- Keep the Player HUD encounter count consistent between the live widget and editor preview.

## Changed

- Use a quality-rated reference assembled from Lowest BIN, 7-day, and 30-day auction prices for HUD guidance and auction protection.
- Remove the template title row from every HUD widget and from the HUD row editor.
- Remove obsolete `title` rows from existing HUD configurations during normalization.

## 1.5.0-beta.2

## Fixed

- Cache the Player HUD's ScamScreener blacklist lookup to avoid repeated render-time lookups and debug-log spam.
- Parse chunked HTTP responses from the Player API correctly.
- Keep the UUID row visible in the Player HUD's `profile` preset.

## Changed

- Player HUD requests without an explicit `profileId` now work with the API's selected-profile resolution.

## 1.5.0-beta.1

- Calculate the Auction Price HUD difference against the API's 7-day average instead of Lowest BIN.
- Keep rendering available player fields when the Player API reports partial or unavailable data.
- Add the `All` Player HUD preset and an option to render unavailable values as `n/a`.
- Move the Player HUD profile selector into the dedicated Player HUD editor.
- Show configured `n/a` rows even when the Player API request itself is unavailable.
- Add a Player HUD layout picker with load, edit, save/update, delete, share, and clipboard import actions.
- Expose a typed `PlayerApiUnavailableException` when the reachable Player API endpoint returns no usable result.
- Show real HUD examples in the row editor and move rows between visible and hidden columns with drag and drop.
- Add support for Minecraft 26.2.x
- Add MidnightLib-backed client configuration for auction protection and MarketGuard HUDs.
- Track personal and co-op bank interest together, plus Allowance income, in the Profit Tracker HUD.
- Add a confirmed settings action for resetting all persisted Profit Tracker data.
- Fix the MidnightLib HUD settings crash caused by missing metadata on custom controls.
- Align the custom HUD editor with MidnightLib's layout and hide duplicate raw list fields.
- Split HUD settings into per-HUD editors with drag-and-drop row ordering.
- Open the settings screen one tick after `/mg` or `/marketguard` so chat closing cannot immediately hide it.

## 1.4.0

- Add support for Minecraft 26.2.x
