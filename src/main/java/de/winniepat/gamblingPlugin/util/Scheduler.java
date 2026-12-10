package de.winniepat.gamblingPlugin.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.Locale;

public final class Scheduler {

    private Scheduler() {
    }

    private static final boolean FOLIA = detectFolia();

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (Throwable ignored) {
        }
        try {
            String name = Bukkit.getName();
            return name != null && name.toLowerCase(Locale.ROOT).contains("folia");
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    /**
     * Runs a task on the owning region of the given player. Safe to call from any thread.
     */
    public static void runForPlayer(Plugin plugin, Player player, long delayTicks, Runnable task) {
        if (player == null) return;
        if (FOLIA) {
            if (delayTicks <= 0) {
                player.getScheduler().run(plugin, t -> task.run(), null);
            } else {
                player.getScheduler().runDelayed(plugin, t -> task.run(), null, delayTicks);
            }
        } else {
            if (delayTicks <= 0) {
                Bukkit.getScheduler().runTask(plugin, task);
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
            }
        }
    }

    /**
     * Runs a task on the owning region of the given entity. Safe to call from any thread.
     */
    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null) return;
        if (FOLIA) {
            entity.getScheduler().run(plugin, t -> task.run(), null);
        } else {
            if (Bukkit.isPrimaryThread()) {
                task.run();
            } else {
                Bukkit.getScheduler().runTask(plugin, task);
            }
        }
    }

    public static void runGlobal(Plugin plugin, long delayTicks, Runnable task) {
        if (FOLIA) {
            if (delayTicks <= 0) {
                Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run());
            } else {
                Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), delayTicks);
            }
        } else {
            if (delayTicks <= 0) {
                Bukkit.getScheduler().runTask(plugin, task);
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
            }
        }
    }

    public static void runAsync(Plugin plugin, Runnable task) {
        if (FOLIA) {
            Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        }
    }
}
