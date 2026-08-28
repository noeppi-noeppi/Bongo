package io.github.noeppi_noeppi.mods.bongo;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

final class LockoutWinner {

    private LockoutWinner() {
    }

    static <T> T select(
            List<T> contenders,
            ToIntFunction<T> score,
            ToLongFunction<T> reachedScoreSequence,
            ToIntFunction<T> stableOrder
    ) {
        return contenders.stream().min(
                Comparator.<T>comparingInt(score).reversed()
                        .thenComparingLong(reachedScoreSequence)
                        .thenComparingInt(stableOrder)
        ).orElseThrow();
    }

    static <T> boolean isGuaranteed(
            T scoreWinner,
            List<T> contenders,
            ToIntFunction<T> score,
            ToIntFunction<T> potentialScore,
            Predicate<T> canStillMeetWinCondition
    ) {
        int winningScore = score.applyAsInt(scoreWinner);
        for (T contender : contenders) {
            if (contender == scoreWinner) continue;
            if (potentialScore.applyAsInt(contender) > winningScore
                    || canStillMeetWinCondition.test(contender)) {
                return false;
            }
        }
        return true;
    }
}
