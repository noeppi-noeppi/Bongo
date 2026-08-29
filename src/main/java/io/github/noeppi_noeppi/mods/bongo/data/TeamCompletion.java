package io.github.noeppi_noeppi.mods.bongo.data;

import io.github.noeppi_noeppi.mods.bongo.Bongo;
import io.github.noeppi_noeppi.mods.bongo.task.Task;

import java.util.BitSet;

public class TeamCompletion {

    private final BitSet winningTasks;

    public TeamCompletion(Bongo bongo, Team team) {
        this(bongo, team, false);
    }

    private TeamCompletion(Bongo bongo, Team team, boolean includeClaimable) {
        this.winningTasks = new BitSet(bongo.taskCount());
        for (int slot = 0; slot < bongo.taskCount(); slot++) {
            boolean winning = bongo.task(slot).isWinningTask(team.completed(slot), team.locked(slot));
            boolean claimable = includeClaimable && bongo.task(slot) != Task.EMPTY
                    && !team.completed(slot) && !team.locked(slot);
            if (winning || claimable) {
                this.winningTasks.set(slot);
            }
        }
    }

    public static TeamCompletion potential(Bongo bongo, Team team) {
        return new TeamCompletion(bongo, team, true);
    }

    public int count() {
        return this.winningTasks.cardinality();
    }

    public boolean has(int task) {
        return task >= 0 && this.winningTasks.get(task);
    }
}
