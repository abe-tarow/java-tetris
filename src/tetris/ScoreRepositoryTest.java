package tetris;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Standalone unit tests for ScoreRepository using embedded H2 database.
 */
public class ScoreRepositoryTest {
    public static void main(String[] args) throws Exception {
        testEmptyDatabaseState();
        testSaveAndTopScoresOrdering();
        testPlayerNameNormalization();
        testFilePersistenceAcrossReopen();
        System.out.println("All ScoreRepository tests passed!");
    }

    private static ScoreRepository createInMemoryRepo() {
        String dbName = "tetris_test_" + UUID.randomUUID().toString().replace("-", "");
        return new ScoreRepository("jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=-1");
    }

    private static void testEmptyDatabaseState() {
        ScoreRepository repo = createInMemoryRepo();
        assertEquals(0, repo.getHighScore(), "Empty DB high score should be 0");
        assertEquals(0, repo.getTotalCount(), "Empty DB count should be 0");
        assertTrue(repo.getTopScores(10).isEmpty(), "Empty DB top scores should be empty");
        assertEquals(1, repo.getRankForScore(500), "First score should rank #1");
    }

    private static void testSaveAndTopScoresOrdering() {
        ScoreRepository repo = createInMemoryRepo();
        repo.saveScore("Alice", 1200, 2, 14);
        repo.saveScore("Bob", 3500, 4, 32);
        repo.saveScore("Charlie", 3500, 5, 41);
        repo.saveScore("Dana", 800, 1, 7);

        assertEquals(4, repo.getTotalCount(), "Total count should be 4");
        assertEquals(3500, repo.getHighScore(), "High score should be 3500");
        assertEquals(3, repo.getRankForScore(2000), "Score 2000 should rank #3 behind two 3500s");

        List<ScoreEntry> top3 = repo.getTopScores(3);
        assertEquals(3, top3.size(), "Limit 3 should return 3 entries");
        assertEquals("Charlie", top3.get(0).playerName(), "Tie on score should prefer higher level");
        assertEquals("Bob", top3.get(1).playerName(), "Second should be Bob");
        assertEquals("Alice", top3.get(2).playerName(), "Third should be Alice");
    }

    private static void testPlayerNameNormalization() {
        ScoreRepository repo = createInMemoryRepo();
        ScoreEntry blank = repo.saveScore("   ", 100, 1, 1);
        assertEquals("플레이어", blank.playerName(), "Blank name should default to 플레이어");

        ScoreEntry longName = repo.saveScore("  VeryLongPlayerNameExceedingLimit  ", 250, 1, 3);
        assertEquals(ScoreRepository.MAX_NAME_LENGTH, longName.playerName().length(), "Long name should be truncated");
        assertEquals("VeryLongPlayerNa", longName.playerName(), "Truncated name content");
    }

    private static void testFilePersistenceAcrossReopen() throws Exception {
        Path baseDir = Path.of("out").toAbsolutePath().normalize();
        Files.createDirectories(baseDir);
        Path tempDir = Files.createTempDirectory(baseDir, "tetris-h2-test-");
        try {
            String dbFilePath = tempDir.resolve("scores_db").toString().replace('\\', '/');
            String jdbcUrl = "jdbc:h2:file:" + dbFilePath;

            ScoreRepository firstSession = new ScoreRepository(jdbcUrl);
            ScoreEntry saved = firstSession.saveScore("PersistedUser", 9900, 9, 85);
            assertTrue(saved.id() > 0, "Saved entry should have positive generated ID");

            ScoreRepository secondSession = new ScoreRepository(jdbcUrl);
            assertEquals(1, secondSession.getTotalCount(), "Reopened file DB should retain record");
            assertEquals(9900, secondSession.getHighScore(), "Reopened file DB should retain high score");
            List<ScoreEntry> scores = secondSession.getTopScores(5);
            assertEquals("PersistedUser", scores.get(0).playerName(), "Reopened record player name");
        } finally {
            try (var stream = Files.walk(tempDir)) {
                stream.sorted((a, b) -> b.compareTo(a)).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (Exception ignored) {
                    }
                });
            }
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("Assertion failed: " + message);
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + " - expected: " + expected + ", actual: " + actual);
        }
    }
}
