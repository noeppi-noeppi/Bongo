package io.github.noeppi_noeppi.mods.bongo.data;

import io.github.noeppi_noeppi.mods.bongo.Bongo;

import java.util.BitSet;

public class TeamCompletion {

    private final BitSet winningTasks;

    public TeamCompletion(Bongo bongo, Team team) {
        this.winningTasks = new BitSet(bongo.taskCount());
        for (int slot = 0; slot < bongo.taskCount(); slot++) {
            if (bongo.task(slot).isWinningTask(team.completed(slot), team.locked(slot))) {
                this.winningTasks.set(slot);
            }
        }
    }

    public int count() {
        return this.winningTasks.cardinality();
    }

    public boolean has(int task) {
        return task >= 0 && this.winningTasks.get(task);
    }
}
