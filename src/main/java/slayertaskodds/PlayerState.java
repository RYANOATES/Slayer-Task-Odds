package slayertaskodds;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class PlayerState
{
    final Map<String, Boolean> checks = new HashMap<>();
    final Map<String, Integer> stats = new HashMap<>();
    final Set<String> quests = new HashSet<>();
    final Set<String> unlocks = new HashSet<>();
    final Set<String> other = new HashSet<>();
    String currentTask;
    SlayerMaster previousTaskMaster;
    boolean slayerCapePerkActive;
    boolean mortimerAccess;
    boolean morytaniaAccess;
    boolean slayerCompletionObserved;
    int mortimerTasksCompleted;
    int mortimerChoices = 2;

    boolean isCurrentTask(String taskName)
    {
        return currentTask != null
            && SlayerTaskChoice.identity(currentTask).equals(SlayerTaskChoice.identity(taskName));
    }

    boolean eligible(SlayerTask task)
    {
        for (Map.Entry<String, Integer> requirement : task.stats.entrySet())
            if (stats.getOrDefault(requirement.getKey(), 0) < requirement.getValue()) return false;
        if (!quests.containsAll(task.quests)) return false;
        if (task.other != null && !other.contains(task.other)) return false;
        if ("Stop the Wyvern".equals(task.unlock)) return !unlocks.contains(task.unlock);
        return task.unlock == null || unlocks.contains(task.unlock);
    }

    int weight(SlayerTask task)
    {
        return task.bonusUnlock != null && unlocks.contains(task.bonusUnlock) ? task.bonusWeight : task.weight;
    }

    PlayerState copy()
    {
        PlayerState copy = new PlayerState();
        copy.checks.putAll(checks);
        copy.stats.putAll(stats);
        copy.quests.addAll(quests);
        copy.unlocks.addAll(unlocks);
        copy.other.addAll(other);
        copy.currentTask = currentTask;
        copy.previousTaskMaster = previousTaskMaster;
        copy.slayerCapePerkActive = slayerCapePerkActive;
        copy.mortimerAccess = mortimerAccess;
        copy.morytaniaAccess = morytaniaAccess;
        copy.slayerCompletionObserved = slayerCompletionObserved;
        copy.mortimerTasksCompleted = mortimerTasksCompleted;
        copy.mortimerChoices = mortimerChoices;
        return copy;
    }
}
