package io.github.noeppi_noeppi.mods.bongo.data;

import com.mojang.serialization.Codec;

import java.util.function.BiPredicate;

public enum WinCondition {

    ONE("bongo.one", (completion, size) -> completion.count() > 0),
    ALL("bongo.all", (completion, size) -> completion.count() == size * size),
    ROWS("bongo.rows", WinCondition::hasRow),
    COLUMNS("bongo.columns", WinCondition::hasColumn),
    DIAGONALS("bongo.diagonals", WinCondition::hasDiagonal),
    ROWS_AND_COLUMNS("bongo.rows_and_columns", (completion, size) -> hasRow(completion, size) || hasColumn(completion, size)),
    DEFAULT("bongo.default", (completion, size) -> hasRow(completion, size) || hasColumn(completion, size) || hasDiagonal(completion, size)),
    ROW_AND_COLUMN("bongo.row_and_column", (completion, size) -> hasRow(completion, size) && hasColumn(completion, size));

    public static final Codec<WinCondition> CODEC = Codec.STRING.xmap(WinCondition::getWinOrDefault, condition -> condition.id);

    public final String id;
    private final BiPredicate<TeamCompletion, Integer> won;

    WinCondition(String id, BiPredicate<TeamCompletion, Integer> won) {
        this.id = id;
        this.won = won;
    }

    public boolean won(TeamCompletion completion, int size) {
        return won.test(completion, size);
    }

    public static WinCondition getWin(String id) {
        for (WinCondition condition : values()) {
            if (condition.id.equalsIgnoreCase(id)) return condition;
        }
        return null;
    }

    public static WinCondition getWinOrDefault(String id) {
        WinCondition condition = getWin(id);
        return condition == null ? DEFAULT : condition;
    }

    private static boolean hasRow(TeamCompletion completion, int size) {
        for (int y = 0; y < size; y++) {
            boolean complete = true;
            for (int x = 0; x < size; x++) complete &= completion.has(x + size * y);
            if (complete) return true;
        }
        return false;
    }

    private static boolean hasColumn(TeamCompletion completion, int size) {
        for (int x = 0; x < size; x++) {
            boolean complete = true;
            for (int y = 0; y < size; y++) complete &= completion.has(x + size * y);
            if (complete) return true;
        }
        return false;
    }

    private static boolean hasDiagonal(TeamCompletion completion, int size) {
        boolean descending = true;
        boolean ascending = true;
        for (int i = 0; i < size; i++) {
            descending &= completion.has(i + size * i);
            ascending &= completion.has((size - 1 - i) + size * i);
        }
        return descending || ascending;
    }
}
