package winterwolfsv.transferable_pets;

import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Minimal Folia-safe scheduling helpers.
 *
 * <p>Folia (Paper's regionized-threading fork) removes {@code org.bukkit.scheduler.BukkitScheduler};
 * every {@code Bukkit.getScheduler()} call throws {@code UnsupportedOperationException}. On Folia,
 * any read/write of an entity, player or world must happen on the region thread that owns it, so we
 * hop onto each target's {@link org.bukkit.entity.Entity#getScheduler() EntityScheduler}.</p>
 */
public final class Folia {

    private Folia() {
    }

    /** Run a task on the region thread that owns {@code entity}. No-op if entity is null. */
    public static void runOnEntity(Plugin plugin, Entity entity, Runnable task) {
        if (entity == null) {
            return;
        }
        // retired callback (entity removed before running) intentionally null
        entity.getScheduler().run(plugin, scheduledTask -> task.run(), null);
    }
}
