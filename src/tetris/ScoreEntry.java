package tetris;

import java.time.LocalDateTime;

/**
 * Immutable score record persisted in the embedded H2 database.
 */
public record ScoreEntry(
    long id,
    String playerName,
    int score,
    int level,
    int lines,
    LocalDateTime createdAt
) {
}
