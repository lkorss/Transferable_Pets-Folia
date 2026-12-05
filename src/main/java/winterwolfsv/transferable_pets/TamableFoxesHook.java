package winterwolfsv.transferable_pets;

import org.bukkit.Bukkit;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

/**
 * Optional integration with TamableFoxes-Folia (plugin name {@code Tamablefoxes}).
 *
 * <p>Vanilla foxes are NOT {@link org.bukkit.entity.Tameable} on Bukkit/Paper: {@code org.bukkit.entity.Fox}
 * extends {@code Animals, Sittable}. TamableFoxes-Folia registers a custom NMS fox
 * ({@code EntityTamableFox}) that tracks ownership itself, and exposes it through its public
 * {@code nmsInterface} ({@code net.seanomik.tamablefoxes.util.NMSInterface}):
 * {@code UUID getFoxOwner(Fox)} and {@code void changeFoxOwner(Fox, Player)}.</p>
 *
 * <p>We use REFLECTION so this plugin has no compile-time dependency on TamableFoxes and still loads
 * standalone. When TamableFoxes-Folia is present, tamed + owned foxes participate in transfers
 * exactly like any other pet, and ownership is changed through TamableFoxes' own NMS path (which
 * keeps its taming state, persistence and AI in sync).</p>
 */
public final class TamableFoxesHook {

    public static final String PLUGIN_NAME = "Tamablefoxes";

    private Object nmsInterface;
    private Method getFoxOwner;
    private Method changeFoxOwner;

    /** Bind to TamableFoxes if it is enabled. Safe to call repeatedly. @return true if bound. */
    public boolean bind() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin(PLUGIN_NAME);
        if (plugin == null) {
            // Fallback: case-insensitive scan (a fork may have re-cased the plugin name).
            for (Plugin candidate : Bukkit.getPluginManager().getPlugins()) {
                if (candidate.getName().equalsIgnoreCase(PLUGIN_NAME)) {
                    plugin = candidate;
                    break;
                }
            }
        }
        if (plugin == null || !plugin.isEnabled()) {
            nmsInterface = null;
            return false;
        }
        try {
            Field field = plugin.getClass().getDeclaredField("nmsInterface");
            field.setAccessible(true);
            Object nms = field.get(plugin);
            if (nms == null) {
                nmsInterface = null;
                return false;
            }
            // Methods are declared on the NMSInterface interface; resolve against the runtime class.
            Method getOwner = findMethod(nms.getClass(), "getFoxOwner", Fox.class);
            Method changeOwner = findMethod(nms.getClass(), "changeFoxOwner", Fox.class, Player.class);
            if (getOwner == null || changeOwner == null) {
                nmsInterface = null;
                return false;
            }
            getOwner.setAccessible(true);
            changeOwner.setAccessible(true);
            this.nmsInterface = nms;
            this.getFoxOwner = getOwner;
            this.changeFoxOwner = changeOwner;
            return true;
        } catch (ReflectiveOperationException | SecurityException e) {
            nmsInterface = null;
            return false;
        }
    }

    public boolean isActive() {
        return nmsInterface != null;
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredMethod(name, params);
            } catch (NoSuchMethodException ignored) {
                // search superclasses + implemented interfaces
            }
            for (Class<?> iface : current.getInterfaces()) {
                try {
                    return iface.getDeclaredMethod(name, params);
                } catch (NoSuchMethodException ignored) {
                    // keep looking
                }
            }
            current = current.getSuperclass();
        }
        return null;
    }

    /** @return true if this entity is a TamableFoxes-Folia tamed fox. */
    public boolean isTamableFox(org.bukkit.entity.Entity entity) {
        return isActive() && entity instanceof Fox;
    }

    /** Owner UUID of a TamableFoxes fox, or null if unowned/not available. */
    public UUID getFoxOwnerUUID(Fox fox) {
        if (!isActive()) {
            return null;
        }
        try {
            Object result = getFoxOwner.invoke(nmsInterface, fox);
            return (result instanceof UUID uuid) ? uuid : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** @return true if {@code player} is the recorded owner of this TamableFoxes fox. */
    public boolean isOwnedBy(Fox fox, Player player) {
        UUID owner = getFoxOwnerUUID(fox);
        return owner != null && owner.equals(player.getUniqueId());
    }

    /** Transfer ownership via TamableFoxes' own NMS path. Call on the fox's region thread. */
    public void changeFoxOwner(Fox fox, Player newOwner) {
        if (!isActive()) {
            return;
        }
        try {
            changeFoxOwner.invoke(nmsInterface, fox, newOwner);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // best-effort; ownership simply won't change if NMS rejects it
        }
    }
}
