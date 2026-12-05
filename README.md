# Transferable Pets (Folia 1.21.11)

Transferable Pets is a Minecraft plugin that allows you to transfer ownership of your pets to other
players in a vanilla style. With this plugin, you simply attach a leash to your pet and perform a
shift + right click action on another player to transfer the ownership of your pet to them.

This project is a **Folia 1.21.11 (Java 21) port** of the original *Transferable Pets* mod. The
original is a **Fabric** mod (`WinterWolfSV/Transferable_Pets`, forked at `lkorss/Transferable_Pets`);
this keeps the exact same mechanic and messages but re-implements it as a **Paper/Folia plugin** with
Folia region-thread safety. It works on its own, and it works together with a tamable-foxes plugin
(see [Works with foxes](#works-with-foxes)).

## Requirements

- **Folia 1.21.11** (not vanilla/Paper/Spigot) with **Java 21**
- `folia-supported` is set; no `BukkitScheduler` is used; everything runs on the owning region thread

## Downloading

Build it yourself, or drop the built jar into `Folia-1.21.11/plugins/`.

```bash
mvn -DskipTests clean package   # artifact: target/transferablepets-folia-1.0.5-FOLIA.jar
```

The upstream original, if you want the Fabric mod instead, is on
[Modrinth](https://modrinth.com/mod/transferable-pets).

## Usage

To transfer ownership of your pet to another player, follow these instructions:

1. Attach your pet to a leash
2. Shift + Right click the player you want to give the pet to
3. All done!

Your pet must be tamed, owned by you, and leashed to you within 6 blocks. Every matching pet in range
is transferred; ownership moves to the other player, the leash moves to them, hearts appear, and both
players get an action-bar message. Works for wolves, cats, parrots, horses, and other tameable pets.

## Works with foxes

**Yes, it works with foxes.** Vanilla foxes are not tameable, but combined with a tamable-foxes
plugin for Folia 1.21.11, your **tamed, owned, leashed fox** is transferred on Shift + right click
just like any other pet, and it keeps working with that plugin's own `/givefox`, taming, sitting and
ownership. Install that foxes plugin alongside this one:

<!-- insert fox plugin link here (you will paste it; a TamableFoxes-style plugin, plugin name Tamablefoxes) -->

[FOX PLUGIN LINK]

This plugin stays standalone if no foxes plugin is installed. When a compatible tamable-foxes plugin
is present, it is detected automatically (plugin name `Tamablefoxes`, public `nmsInterface` with
`getFoxOwner(Fox)` / `changeFoxOwner(Fox, Player)`, `org.bukkit.entity.Fox`); a foxes plugin that
instead makes foxes ordinary Bukkit `org.bukkit.entity.Tameable` also works with no extra setup. A
foxes plugin that only forks to Folia but renames those or does not expose fox ownership will not
transfer foxes; ordinary tameable pets are unaffected.

## Source Code

The original source code is on [GitHub](https://github.com/WinterWolfSV/transferable_pets) (fork:
`lkorss/Transferable_Pets`) under the CC-BY-NC 4.0 License. This Folia port keeps that license.
More information about the license can be found under the [License](#license) section.

## License

Transferable Pets is released under the CC-BY-NC-4.0 License. This license allows you to use, modify,
and distribute it for non-commercial purposes, as long as you credit the original author and include
a copy of the license in any redistributed versions. Original author: WinterWolfSV.

## Bugs and Feedback

Bug reports can be submitted either through
the [GitHub Issues](https://github.com/WinterWolfSV/transferable_pets/issues) page of the original
Transferable Pets repository or by contacting the original author on Discord (winterwolfsv). Please
provide as much information as possible, including steps to reproduce the issue, error messages, and
any relevant screenshots or log files. Your feedback is greatly appreciated and will help improve the
plugin for all users.
