package winterwolfsv.transferable_pets;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fox;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Faithful port of {@code winterwolfsv.transferable_pets.mixin.PlayerEntityMixin} to a Folia-safe
 * Bukkit/Paper listener, with added TamableFoxes-Folia integration.
 *
 * <p>Original Fabric behavior reproduced:</p>
 * <ul>
 *   <li>trigger: {@code PlayerEntity.interact} at TAIL; target must be a player; MAIN_HAND only;</li>
 *   <li>player must be sneaking (Shift) and be a server player;</li>
 *   <li>scan {@code world.getOtherEntities(player, Box.of(player.getPos(), 12,12,12), VALID_ENTITY)}
 *       (i.e. a 12x12x12 box around the player = +/-6 blocks);</li>
 *   <li>entity must be {@code AnimalEntity}; {@code isLeashed() && getLeashHolder() == player};</li>
 *   <li>entity must be {@code TameableEntity} with {@code getOwner() == player};</li>
 *   <li>{@code setOwner(targetPlayer)}; {@code detachLeash(...)} then {@code attachLeash(targetPlayer,...)};</li>
 *   <li>7 heart particles on pet + 7 on target player;</li>
 *   <li>action-bar messages to sender and target.</li>
 * </ul>
 *
 * <p><b>Folia changes:</b> no BukkitScheduler; the event thread is not assumed. We never touch
 * entities on the event thread. Scanning happens on the clicking player's region thread; every pet is
 * mutated on its own {@code EntityScheduler}; every player is messaged / spawned particles onto on
 * its own {@code EntityScheduler}; target player is re-validated when its turn comes.</p>
 *
 * <p><b>TamableFoxes-Folia:</b> vanilla Bukkit {@code Fox} is not {@code Tameable}; TamableFoxes
 * tracks fox ownership itself. Tamed + owned foxes are transferred via TamableFoxes' public
 * {@code nmsInterface} (see {@link TamableFoxesHook}). A fox that is not tamed/owned is skipped.</p>
 */
public final class TransferablePetsListener implements Listener {

    /** Original scan box: Box.of(center, 12, 12, 12) -> +/-6 blocks on each axis. */
    private static final double SCAN_RADIUS = 6.0;
    private static final String PERMISSION = "transferablepets.transfer";

    private static final Component SENDER_SUFFIX = Component.text(" is now the owner of ");
    private static final Component TARGET_PREFIX_MID = Component.text(" has transferred ");
    private static final Component TARGET_SUFFIX = Component.text(" to you");

    private final TransferablePets plugin;
    private final TamableFoxesHook tamableFoxes;
    private final Random random = new Random();

    public TransferablePetsListener(TransferablePets plugin, TamableFoxesHook tamableFoxes) {
        this.plugin = plugin;
        this.tamableFoxes = tamableFoxes;
    }

    // Observe only; never cancel/modify. MONITOR + ignoreCancelled = safe coexistence with TamableFoxes-Folia.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return; // MAIN_HAND only
        }
        if (!(event.getRightClicked() instanceof Player target)) {
            return; // original requires clicking another player
        }

        Player player = event.getPlayer();

        // Read no entity state here (event thread). Hop to the clicking player's region thread.
        Folia.runOnEntity(plugin, player, () -> handleTransfer(player, target));
    }

    private void handleTransfer(Player player, Player target) {
        if (!player.isOnline() || !player.isValid()) {
            return;
        }
        if (!player.isSneaking()) {
            return; // Shift + right-click
        }
        if (!player.hasPermission(PERMISSION)) {
            return;
        }
        // Target validity is re-checked on the target's own scheduler before messaging / re-leashing.

        World world = player.getWorld();
        Location center = player.getLocation();

        // Collect candidates WITHOUT reading any pet state here. Original scans all valid entities
        // then filters; on Folia we only gather `Animals`, then hop each pet to its own region thread
        // and apply the original filters there (isValid, isLeashed+holder==player, owned-by-player).
        List<Animals> candidates = new ArrayList<>();
        for (Entity entity : world.getNearbyEntities(center, SCAN_RADIUS, SCAN_RADIUS, SCAN_RADIUS)) {
            if (entity instanceof Animals animal) {
                candidates.add(animal);
            }
        }

        UUID playerId = player.getUniqueId();

        for (Animals animal : candidates) {
            // Mutate + re-check the pet on ITS OWN region thread.
            Folia.runOnEntity(plugin, animal, () -> transferPet(animal, player, target, playerId));
        }
    }

    private void transferPet(Animals animal, Player player, Player target, UUID playerId) {
        // Re-validate on the pet's own thread (state may have changed since scanning).
        if (!animal.isValid() || animal.isDead()) {
            return;
        }
        if (!animal.isLeashed() || !player.equals(animal.getLeashHolder())) {
            return;
        }
        // Original `pet.getOwner() == player`. On Folia, re-checked here on the pet's region thread.
        boolean tamableFox = animal instanceof Fox && tamableFoxes.isTamableFox(animal);
        if (!isOwnedByReChecked(animal, playerId, tamableFox)) {
            return;
        }
        // Re-validate target is still a valid online player (clicked player shares the player's region).
        if (!target.isOnline() || !target.isValid()) {
            return;
        }

        World world = animal.getWorld();
        Component petName = petDisplayName(animal);

        // 1) transfer ownership
        if (tamableFox && animal instanceof Fox fox) {
            tamableFoxes.changeFoxOwner(fox, target); // TamableFoxes-Folia NMS path
        } else if (animal instanceof Tameable tameable) {
            tameable.setOwner(target); // org.bukkit.entity.AnimalTamer
        }

        // 2) transfer leash: detach then attach to target player
        try {
            animal.setLeashHolder(null);
            animal.setLeashHolder(target);
        } catch (IllegalStateException ignored) {
            // some mobs can't be leashed on this server; ownership transfer still stands
        }

        // 3) hearts on pet (pet's region thread)
        spawnHearts(world, animal); // original showHearts(world, animal)

        // hearts on target player must run on target's region thread
        Folia.runOnEntity(plugin, target, () -> {
            if (target.isValid()) {
                spawnHearts(target.getWorld(), target); // original showHearts(world, targetPlayer)
            }
        });

        // 4) action-bar messages; build each message and send on the recipient's own region thread.
        // Original strings (Fabric): sender -> "<target> is now the owner of <pet>";
        //                            target -> "<sender> has transferred <pet> to you"
        Folia.runOnEntity(plugin, player, () -> {
            if (player.isOnline()) {
                Component msg = target.displayName().append(SENDER_SUFFIX).append(petName);
                player.sendActionBar(msg);
            }
        });
        Folia.runOnEntity(plugin, target, () -> {
            if (target.isOnline()) {
                Component msg = player.displayName().append(TARGET_PREFIX_MID).append(petName).append(TARGET_SUFFIX);
                target.sendActionBar(msg);
            }
        });
    }

    private boolean isOwnedByReChecked(Animals animal, UUID playerId, boolean tamableFox) {
        if (tamableFox && animal instanceof Fox fox) {
            UUID owner = tamableFoxes.getFoxOwnerUUID(fox);
            return owner != null && owner.equals(playerId);
        }
        if (animal instanceof Tameable tameable) {
            UUID owner = tameable.getOwnerUniqueId();
            return tameable.isTamed() && owner != null && owner.equals(playerId);
        }
        return false;
    }

    private Component petDisplayName(Animals animal) {
        Component custom = animal.customName();
        if (custom != null) {
            return custom;
        }
        // vanilla fallback ~ Fabric animal.getDisplayName(); translatable type name
        return Component.translatable(animal.getType().translationKey());
    }

    /**
     * Original showHearts, faithfully reproduced. Fabric:
     * {@code world.spawnParticles(HEART, entity.getParticleX(1.0), entity.getRandomBodyY() + 0.5,
     * entity.getParticleZ(1.0), 1, d, e, f, 1)} with d/e/f = gaussian * 0.02, x7.
     */
    private void spawnHearts(World world, org.bukkit.entity.Entity entity) {
        Location loc = entity.getLocation();
        double x0 = loc.getX();
        double y0 = loc.getY();
        double z0 = loc.getZ();
        double height = entity.getHeight();
        for (int i = 0; i < 7; i++) {
            double d = random.nextGaussian() * 0.02;
            double e = random.nextGaussian() * 0.02;
            double f = random.nextGaussian() * 0.02;
            // getParticleX(1.0) = x + (rand-0.5)*1.0 ; getRandomBodyY()+0.5 = y + rand*height + 0.5 ; getParticleZ(1.0)
            double x = x0 + (random.nextDouble() - 0.5);
            double y = y0 + random.nextDouble() * height + 0.5;
            double z = z0 + (random.nextDouble() - 0.5);
            world.spawnParticle(Particle.HEART, new Location(world, x, y, z), 1, d, e, f, 1.0);
        }
    }
}
