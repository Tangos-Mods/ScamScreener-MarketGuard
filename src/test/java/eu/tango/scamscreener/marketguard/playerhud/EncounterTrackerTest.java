package eu.tango.scamscreener.marketguard.playerhud;

import eu.tango.scamscreener.marketguard.profittracker.ProfitTracker;
import net.minecraft.client.Minecraft;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EncounterTrackerTest {
    private static final String LOCAL_PLAYER = "00000000-0000-0000-0000-000000000001";
    private static final String OTHER_PLAYER = "00000000-0000-0000-0000-000000000002";

    @AfterEach
    void resetTracker() {
        EncounterTracker.resetForTests();
    }

    @Test
    void countsAPlayerOnlyOncePerLobbyAndAgainAfterChangingLobbies(@TempDir Path tempDir) {
        EncounterTracker.setStorePathForTests(tempDir.resolve("encounters.db"));
        List<EncounterTracker.PlayerIdentity> players = List.of(
                new EncounterTracker.PlayerIdentity(LOCAL_PLAYER),
                new EncounterTracker.PlayerIdentity(OTHER_PLAYER)
        );

        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);
        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);
        assertEquals(1, EncounterTracker.timesSeen(OTHER_PLAYER));

        EncounterTracker.observeLobbyForTests("mini456B", LOCAL_PLAYER, players);
        assertEquals(2, EncounterTracker.timesSeen(OTHER_PLAYER));
        assertEquals(2, EncounterTracker.timesSeen(OTHER_PLAYER.replace("-", "")));
    }

    @Test
    void keepsTheCurrentLobbyDeduplicationAfterReload(@TempDir Path tempDir) {
        Path path = tempDir.resolve("encounters.db");
        EncounterTracker.setStorePathForTests(path);
        List<EncounterTracker.PlayerIdentity> players = List.of(
                new EncounterTracker.PlayerIdentity(OTHER_PLAYER)
        );

        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);
        EncounterTracker.reloadForTests();
        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);

        assertEquals(1, EncounterTracker.timesSeen(OTHER_PLAYER));
    }

    @Test
    void skipsSqliteWhenLobbyAndPlayersAreUnchanged(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("encounters.db");
        EncounterTracker.setStorePathForTests(path);
        List<EncounterTracker.PlayerIdentity> players = List.of(
                new EncounterTracker.PlayerIdentity(OTHER_PLAYER)
        );

        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);
        Files.delete(path);
        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);

        assertFalse(Files.exists(path));
        assertEquals(1, EncounterTracker.timesSeen(OTHER_PLAYER));
    }

    @Test
    void retriesTheEncounterAfterAFailedWrite(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("encounters.db");
        EncounterTracker.setStorePathForTests(path);
        List<EncounterTracker.PlayerIdentity> players = List.of(
                new EncounterTracker.PlayerIdentity(OTHER_PLAYER)
        );

        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, players);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path.toAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER reject_encounters BEFORE INSERT ON encounters BEGIN SELECT RAISE(ABORT, 'locked'); END");
        }
        EncounterTracker.observeLobbyForTests("mini456B", LOCAL_PLAYER, players);
        assertEquals(1, EncounterTracker.timesSeen(OTHER_PLAYER));

        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path.toAbsolutePath());
             Statement statement = connection.createStatement()) {
            statement.execute("DROP TRIGGER reject_encounters");
        }
        EncounterTracker.observeLobbyForTests("mini456B", LOCAL_PLAYER, players);
        assertEquals(2, EncounterTracker.timesSeen(OTHER_PLAYER));
    }

    @Test
    void storesEncounterHistoryInSqlite(@TempDir Path tempDir) throws Exception {
        Path path = tempDir.resolve("encounters.db");
        EncounterTracker.setStorePathForTests(path);

        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, List.of(new EncounterTracker.PlayerIdentity(OTHER_PLAYER)));

        assertEquals("SQLite format 3\u0000", new String(java.nio.file.Files.readAllBytes(path), 0, 16, StandardCharsets.US_ASCII));
    }

    @Test
    void migratesExistingJsonHistoryToSqlite(@TempDir Path tempDir) throws Exception {
        Path databasePath = tempDir.resolve("encounters.db");
        Files.writeString(tempDir.resolve("encounters.json"), """
                {
                  "currentLobby": "mini123A",
                  "currentLobbyPlayers": ["00000000-0000-0000-0000-000000000002"],
                  "encounters": {
                    "00000000-0000-0000-0000-000000000002": {"timesSeen": 3}
                  }
                }
                """);
        EncounterTracker.setStorePathForTests(databasePath);

        EncounterTracker.reloadForTests();
        EncounterTracker.observeLobbyForTests("mini123A", LOCAL_PLAYER, List.of(new EncounterTracker.PlayerIdentity(OTHER_PLAYER)));

        assertEquals(3, EncounterTracker.timesSeen(OTHER_PLAYER));
        assertEquals("SQLite format 3\u0000", new String(Files.readAllBytes(databasePath), 0, 16, StandardCharsets.US_ASCII));
    }

    @Test
    void anotherHypixelGameEndsTheSkyBlockSession() throws Exception {
        assertFalse(locrawEndsTheSession("{\"server\":\"mini34B\",\"gametype\":\"SKYBLOCK\",\"mode\":\"hub\"}"));
        assertFalse(locrawEndsTheSession("{\"server\":\"limbo\"}"));
        assertTrue(locrawEndsTheSession("{\"server\":\"mini12A\",\"gametype\":\"BEDWARS\",\"mode\":\"EIGHT_ONE\"}"));
    }

    private static boolean locrawEndsTheSession(String response) throws Exception {
        Method welcome = ProfitTracker.class.getDeclaredMethod("tryStartSkyBlockSession", String.class);
        welcome.setAccessible(true);
        welcome.invoke(null, "Welcome to Hypixel SkyBlock!");
        Field awaiting = EncounterTracker.class.getDeclaredField("awaitingLocrawUntil");
        awaiting.setAccessible(true);
        awaiting.setLong(null, Long.MAX_VALUE);
        Method handle = EncounterTracker.class.getDeclaredMethod("handleLocrawResponse", String.class, boolean.class, Minecraft.class);
        handle.setAccessible(true);
        assertTrue((boolean) handle.invoke(null, response, false, null));
        return !ProfitTracker.isSkyBlockSessionActive();
    }
}
