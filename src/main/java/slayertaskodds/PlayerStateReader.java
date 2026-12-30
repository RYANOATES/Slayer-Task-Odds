package slayertaskodds;

import java.util.HashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.InventoryID;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.ItemID;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.VarbitID;
import net.runelite.api.gameval.VarPlayerID;
import net.runelite.client.config.ConfigManager;

final class PlayerStateReader
{
    private static final Map<String, Integer> UNLOCKS = new HashMap<>();
    static
    {
        UNLOCKS.put("Seeing red", VarbitID.SLAYER_UNLOCK_REDDRAGONS);
        UNLOCKS.put("I hope you mith me", VarbitID.SLAYER_UNLOCK_MITHRILDRAGONS);
        UNLOCKS.put("Watch the birdie", VarbitID.SLAYER_UNLOCK_AVIANSIES);
        UNLOCKS.put("Hot stuff", VarbitID.SLAYER_UNLOCK_TZHAAR);
        UNLOCKS.put("Reptile got ripped", VarbitID.SLAYER_UNLOCK_LIZARDMEN);
        UNLOCKS.put("Like a boss", VarbitID.SLAYER_UNLOCK_BOSSES);
        UNLOCKS.put("Stop the Wyvern", VarbitID.SLAYER_UNLOCK_FOSSILWYVERNBLOCK);
        UNLOCKS.put("Basilocked", VarbitID.SLAYER_UNLOCK_BASILISK);
        UNLOCKS.put("Unlock vampyres", VarbitID.SLAYER_UNLOCK_VAMPYRES);
        UNLOCKS.put("I Wildy More Slayer", VarbitID.SLAYER_UNLOCK_WILDY_EXTRATASKS);
        UNLOCKS.put("Warped Reality", VarbitID.SLAYER_UNLOCK_WARPED_CREATURES);
        UNLOCKS.put("Wings Spread", VarbitID.SLAYER_UNLOCK_GRYPHONS);
        UNLOCKS.put("Lured In", VarbitID.SLAYER_UNLOCK_AQUANITES);
        UNLOCKS.put("Chance of Heavy Frost", VarbitID.SLAYER_WEIGHTED_LONGER_FROST_DRAGONS);
    }

    static List<String> unlockNames()
    {
        List<String> names = new ArrayList<>(UNLOCKS.keySet());
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    static PlayerState read(Client client, ConfigManager configManager, Map<SlayerMaster, List<SlayerTask>> tables)
    {
        PlayerState state = new PlayerState();
        state.currentTask = currentTask(client);
        state.previousTaskMaster = SlayerMaster.byGameId(client.getVarbitValue(VarbitID.SLAYER_MASTER));
        state.mortimerTasksCompleted = client.getVarpValue(VarPlayerID.SLAYER_MORTIMER_TASKS_COMPLETED);
        state.mortimerChoices = state.mortimerTasksCompleted >= 50 ? 3 : 2;
        state.mortimerAccess = client.getVarbitValue(VarbitID.FFG_MORTIMER_INTRO) > 0
            || Quest.FALLEN_FROM_GRACE.getState(client) == QuestState.FINISHED;
        state.morytaniaAccess = client.getVarbitValue(VarbitID.MORYTANIA_VISITED) > 0
            || Quest.PRIEST_IN_PERIL.getState(client) == QuestState.FINISHED;
        state.slayerCompletionObserved = client.getVarbitValue(VarbitID.SLAYER_TASKS_COMPLETED) > 0
            || client.getVarbitValue(VarbitID.SLAYER_WILDERNESS_TASKS_COMPLETED) > 0
            || state.mortimerTasksCompleted > 0;
        state.checks.put("Mortimer access", state.mortimerAccess);
        state.slayerCapePerkActive = containsSlayerCape(client.getItemContainer(InventoryID.INVENTORY))
            || containsSlayerCape(client.getItemContainer(InventoryID.EQUIPMENT));
        for (Skill skill : Skill.values())
            if (skill != Skill.OVERALL) state.stats.put(skill.getName(), client.getRealSkillLevel(skill));
        state.stats.put("Combat", client.getLocalPlayer().getCombatLevel());
        Set<String> requiredQuests = new HashSet<>();
        for (List<SlayerTask> tasks : tables.values()) collectQuests(tasks, requiredQuests);
        requiredQuests.add("Shilo Village");
        requiredQuests.add("Lost City");
        for (String name : requiredQuests)
        {
            Quest quest = quest(name);
            QuestState progress = quest.getState(client);
            boolean started = name.equals("Dragon Slayer") || name.equals("Desert Treasure");
            if (progress == QuestState.FINISHED || started && progress == QuestState.IN_PROGRESS)
                state.quests.add(name);
        }
        UNLOCKS.forEach((name, varbit) -> {
            if (client.getVarbitValue(varbit) > 0) state.unlocks.add(name);
        });
        if (client.getVarbitValue(VarbitID.SLAYER_TOGGLEOFF_FOSSILWYVERNBLOCK) > 0)
            state.unlocks.remove("Stop the Wyvern");
        if (client.getVarbitValue(VarbitID.BRUT_CRAFT_SHIP) >= 1)
            state.other.add("Ancient Cavern");
        if (state.stats.getOrDefault("Strength", 0) >= 60 || state.stats.getOrDefault("Agility", 0) >= 60)
            state.other.add("Access GWD");
        // Remember a key observed in inventory/bank for this RS account, even if later banked.
        boolean keyKnown = client.getVarbitValue(VarbitID.GARGBOSS_UNLOCKED_ROOF) > 0
            || containsKey(client.getItemContainer(InventoryID.INVENTORY))
            || containsKey(client.getItemContainer(InventoryID.BANK));
        boolean keyRemembered = Boolean.TRUE.equals(configManager.getRSProfileConfiguration(SlayerOddsConfig.GROUP, "brittleKeySeen", boolean.class));
        if (keyKnown && !keyRemembered) configManager.setRSProfileConfiguration(SlayerOddsConfig.GROUP, "brittleKeySeen", true);
        if (keyKnown || keyRemembered)
            state.other.add("Brittle Key");
        if (Quest.ENTER_THE_ABYSS.getState(client) == QuestState.FINISHED) state.other.add("Access Abyss");
        for (String name : requiredQuests) state.checks.put(name + (name.equals("Dragon Slayer") || name.equals("Desert Treasure") ? " started" : " completed"), state.quests.contains(name));
        for (String name : UNLOCKS.keySet()) state.checks.put(name, state.unlocks.contains(name));
        for (String name : new String[] {"Ancient Cavern", "Access GWD", "Brittle Key", "Access Abyss"})
            state.checks.put(name, state.other.contains(name));
        state.checks.put("Thieving at least 23", state.stats.getOrDefault("Thieving", 0) >= 23);
        state.checks.put("Firemaking at least 33", state.stats.getOrDefault("Firemaking", 0) >= 33);
        state.checks.put("Magic at least 50", state.stats.getOrDefault("Magic", 0) >= 50);
        return state;
    }

    private static String currentTask(Client client)
    {
        // Keep reading SLAYER_TARGET when SLAYER_COUNT reaches zero: the game
        // still treats the completed assignment as current until another task is assigned.
        int taskId = client.getVarpValue(VarPlayerID.SLAYER_TARGET);
        if (taskId <= 0) return null;

        // The game uses task ID 98 for the grouped Bosses assignment.
        if (taskId == 98) return "Bosses";

        List<Integer> rows = client.getDBRowsByValue(DBTableID.SlayerTask.ID,
            DBTableID.SlayerTask.COL_ID, 0, taskId);
        if (rows == null || rows.isEmpty()) return null;
        Object[] names = client.getDBTableField(rows.get(0), DBTableID.SlayerTask.COL_NAME_UPPERCASE, 0);
        return names == null || names.length == 0 ? null : String.valueOf(names[0]);
    }

    private static boolean containsKey(ItemContainer container)
    {
        if (container == null) return false;
        for (Item item : container.getItems()) if (item.getId() == ItemID.BRITTLE_KEY) return true;
        return false;
    }

    private static boolean containsSlayerCape(ItemContainer container)
    {
        if (container == null) return false;
        for (Item item : container.getItems())
            if (item.getId() == ItemID.SLAYER_CAPE || item.getId() == ItemID.SLAYER_CAPET) return true;
        return false;
    }

    private static void collectQuests(List<SlayerTask> tasks, Set<String> quests)
    {
        for (SlayerTask task : tasks)
        {
            quests.addAll(task.quests);
            if (task.subtasks != null) collectQuests(task.subtasks, quests);
        }
    }

    static Quest quest(String name)
    {
        switch (name)
        {
            case "Dragon Slayer": return Quest.DRAGON_SLAYER_I;
            case "Desert Treasure": return Quest.DESERT_TREASURE_I;
            case "Desert Treasure 2": return Quest.DESERT_TREASURE_II__THE_FALLEN_EMPIRE;
            default: return Quest.valueOf(name.toUpperCase(Locale.ROOT).replace("!", "").replace(' ', '_'));
        }
    }
}
