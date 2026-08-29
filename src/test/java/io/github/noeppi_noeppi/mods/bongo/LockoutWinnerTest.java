package io.github.noeppi_noeppi.mods.bongo;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockoutWinnerTest {

    private record Standing(int score, long sequence, int order, int potentialScore, boolean canStillWin) {
    }

    @Test
    void selectsTheUniqueHighestScore() {
        Standing first = new Standing(9, 10, 0, 9, false);
        Standing winner = new Standing(10, 20, 1, 10, false);
        Standing third = new Standing(8, 5, 2, 8, false);

        assertSame(winner, select(List.of(first, winner, third)));
    }

    @Test
    void equalScoreUsesTheEarliestReachSequence() {
        Standing winner = new Standing(9, 10, 1, 9, false);
        Standing second = new Standing(9, 20, 0, 9, false);

        assertSame(winner, select(List.of(second, winner)));
    }

    @Test
    void exactTieUsesStableTeamOrder() {
        Standing winner = new Standing(9, 10, 0, 9, false);
        Standing second = new Standing(9, 10, 1, 9, false);

        assertSame(winner, select(List.of(second, winner)));
    }

    @Test
    void winnerIsGuaranteedWhenRivalsCanOnlyTieLater() {
        Standing winner = new Standing(10, 10, 0, 10, false);
        Standing rival = new Standing(9, 20, 1, 10, false);
        Standing third = new Standing(8, 30, 2, 9, false);
        List<Standing> standings = List.of(winner, rival, third);

        assertTrue(guaranteed(winner, standings));
    }

    @Test
    void winnerIsNotGuaranteedWhenARivalCanOvertake() {
        Standing winner = new Standing(10, 10, 0, 10, false);
        Standing rival = new Standing(8, 20, 1, 11, false);

        assertFalse(guaranteed(winner, List.of(winner, rival)));
    }

    @Test
    void winnerIsNotGuaranteedWhileARivalCanStillMakeALine() {
        Standing winner = new Standing(10, 10, 0, 10, false);
        Standing rival = new Standing(8, 20, 1, 9, true);

        assertFalse(guaranteed(winner, List.of(winner, rival)));
    }

    private static Standing select(List<Standing> standings) {
        return LockoutWinner.select(standings, Standing::score, Standing::sequence, Standing::order);
    }

    private static boolean guaranteed(Standing winner, List<Standing> standings) {
        return LockoutWinner.isGuaranteed(
                winner,
                standings,
                Standing::score,
                Standing::potentialScore,
                Standing::canStillWin
        );
    }
}
