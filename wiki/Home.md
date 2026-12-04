# Villager Market

Use one **Villager Market** to browse trades from several villagers, or turn it into a **Market Automaton** to repeat a trade while you work elsewhere.

[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/villager-market/files/all) · [Release notes](https://github.com/MinecraftModDevelopmentMods/Villager-Market/blob/main/CHANGELOG.md) · [Report a problem](https://github.com/MinecraftModDevelopmentMods/Villager-Market/issues)

## Choose a jar

This page describes the 2.0.2 build. Check the file's Minecraft version and loader before installing. A dedicated server and its players should use the same build.

| Minecraft | Loader | Java | File for 2.0.2 |
| --- | --- | --- | --- |
| 1.12.2 | Forge 14.23.5.2864 | 8 | `villagermarket-forge-1.12.2-2.0.2.jar` |
| 1.20.1 | Forge 47.1.3 | 17 | `villagermarket-forge-1.20.1-2.0.2.jar` |
| 1.21.1 | NeoForge | 21 | `villagermarket-neoforge-1.21.1-2.0.2.jar` |
| 26.3 | NeoForge | 25 | `villagermarket-neoforge-26.3-2.0.2.jar` |
| 26.3 | Fabric and [Fabric API](https://modrinth.com/mod/fabric-api) | 25 | `villagermarket-fabric-26.3-2.0.2.jar` |

Put the matching jar in your instance's `mods` folder. Keep only one version of Villager Market installed.

## Upgrade an existing Forge 1.12.2 world

1. Close Minecraft or stop the server. Back up the **entire world folder** and keep your original modpack.
2. Make a test copy. Keep Minecraft at 1.12.2 and replace only the old Villager Market jar. The upgrade from 1.0.2 was tested with Forge 14.23.5.2864.
3. Open the copy. If Forge reports missing Villager Market blocks or items, stop without accepting removal. Check the jar and restore the backup before trying again.
4. Visit a market, check stored stacks, make a trade, then save and reopen the copy. Your old markets should still be manual blocks.

Keep the backup even after a successful upgrade. The old 1.0.2 jar cannot load new automatons. To roll back, restore the original world and modpack together.

## Make your first trade

Surround an emerald block with eight planks in a crafting table. On 1.12.2 the recipe accepts the `plankWood` and `blockEmerald` ore dictionary entries.

Place the market near your villagers and right-click it. Choose a profession or a named villager, then select a trade. **Show All** includes trades you cannot currently buy. Switch to **Available** to hide them.

Scroll the professions and offers separately with the mouse wheel, or drag the scrollbar beside the offers. A red cross marks a locked trade. When you select an offer, the slots beside the purchase buttons show how many of each payment item you have.

An offer marked **[3 / 7]** means you can afford three purchases and the villager has seven uses left. **x1** buys once. **xN** buys as many as your payment and the remaining stock allow. The market uses your main inventory and hotbar. If a result won't fit, it drops at your feet.

## Automate a trade

Place a Villager Market directly above a hopper **in the crafting grid**. Place the resulting Market Automaton in the world, open it and click an offer to select it. The selection survives a stock lock. You can take payment back out of the window.

| Connection | Purpose |
| --- | --- |
| Top or sides | Feed the selected trade's first and optional second payment |
| Bottom | Take the result |
| Redstone button | Ignore the signal, run while powered, or run while unpowered |

**Collect XP**. The automaton stores experience from its own purchases, even across restarts. The button shows the number of stored orbs. Click it to spawn them at your feet. Large payouts combine orbs of equal value and keep all the XP. Anyone using the machine can claim the shared balance. Breaking the machine releases any remaining XP there.

The machine makes at most one purchase every eight ticks. It waits if a payment is missing or the whole result won't fit. **Similar** picks the cheapest matching trade the inputs can pay for. Item details matter, including enchantments. A price change alone keeps a trade eligible.

## Choose who supplies the trade

**Minecraft 1.20.1 and later.** Both blocks follow villagers linked to the village by a bed, bell or job site. An automaton checks the blocks one, two and three spaces straight above it. The first job site wins, even through a solid floor. Place a floor block at +1 and a claimed lectern at +2 to trade only with its librarian. An unclaimed nearer job site pauses trading. Clear all job sites from those three positions to return to village trading. Check for overhead workstations when upgrading an existing setup.

**Forge 1.12.2.** The manual market and **Village** mode use the nearest village's center and radius. Without a nearby village they search up to 16 blocks on each axis. Only loaded villagers can trade.

### Build two stalls side by side on 1.12.2

Put two automatons next to each other. Open each one and click **Village** at the top right to switch to **Stall**. Place a solid counter on each machine and a villager on each counter. Each villager's feet are now two blocks above its machine.

| Height above the machine | Example |
| --- | --- |
| +3 | Highest eligible position for a villager's feet |
| +2 | Villager standing on the counter |
| +1 | Counter, or the villager's feet if you omit the counter |
| 0 | Market Automaton in Stall mode |

Only villagers directly above the machine count. The lowest eligible villager wins. At the same height, the one closest to the center wins, with a stable tie-breaker. A locked or different trade still keeps that villager in charge. The machine never buys from the next stall.

**No villager above** means the machine is waiting. It keeps its payment and selected trade. A replacement can resume that trade. Switch back to **Village** to restore the profession list and Similar preference.

### Keep a villager behind the counter

Click the **open padlock** immediately left of **Stall** to hold the current villager in the center of their standing block. An empty stall waits for its first eligible villager. Give them solid footing and headroom. The machine remembers its choice across restarts and holds the villager even if trading is paused. If the villager dies, the lock waits for a replacement. Each nearby player sees the villager face them locally.

Click the **closed padlock** to release the villager and keep Stall mode. Switching to Village or breaking the automaton also releases them. Existing stalls start unlocked. The **[locked]** label on an offer refers to trade stock.

## Build from source

Use JDK 25 for the root Gradle project. The builds use Java 8, 17, 21 and 25 toolchains. Run `./gradlew collectJars` on Linux or macOS, or `gradlew.bat collectJars` on Windows. The five installable jars go to `build/libs/<version>/`. For 1.12.2 alone, run `bash gradlew build` or `gradlew.bat build` under JDK 8 in `legacy/forge-1.12.2/` and take the jar from that project's `build/libs/`.

In IntelliJ IDEA, import the root Gradle project and choose a shared configuration from **Villager Market**. Client and Server are available for all five targets. Use the GameTest configurations for automated runs and the NeoForge Data configurations for data generation. The 1.12.2 configurations invoke the separate Java 8 wrapper.
