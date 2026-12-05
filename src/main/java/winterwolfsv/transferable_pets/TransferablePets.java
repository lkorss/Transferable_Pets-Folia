package winterwolfsv.transferable_pets;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Transferable Pets — Folia 1.21.11 port of WinterWolfSV/Transferable_Pets (originally a Fabric mod),
 * made to work together with TamableFoxes-Folia.
 *
 * <p>Mechanic (unchanged from the original): <b>Shift + right-click another player</b> while your
 * pet is <b>tamed, owned by you, and leashed to you</b> within 6 blocks; ownership of every such pet
 * is transferred to that player, the leash is moved to them, hearts spawn, and both players get an
 * action-bar message.</p>
 *
 * <p>Folia: {@code folia-supported: true}; no {@code BukkitScheduler}; all entity/player/world access
 * happens on the owning region thread via {@code EntityScheduler}. See {@link TransferablePetsListener}.</p>
 *
 * <p>TamableFoxes-Folia integration is optional and reflective; see {@link TamableFoxesHook}.</p>
 */
public final class TransferablePets extends JavaPlugin {

    private final TamableFoxesHook tamableFoxes = new TamableFoxesHook();

    @Override
    public void onEnable() {
        // Bind after all plugins enabled (we are softdepend-loaded after Tamablefoxes anyway).
        boolean bound = tamableFoxes.bind();
        getServer().getPluginManager().registerEvents(new TransferablePetsListener(this, tamableFoxes), this);
        getLogger().info("TransferablePets enabled (Folia 1.21.11). TamableFoxes-Folia integration: "
                + (bound ? "active" : "not detected; standalone mode") + ".");
    }

    public TamableFoxesHook getTamableFoxesHook() {
        return tamableFoxes;
    }
}
