# LuxSMP Core

A server-side Fabric mod for **Minecraft 26.3** that adds machines, a rotating black market,
timed boosts, consumables, cosmetics and loot crates to an SMP — integrated directly with
**EconomyCraft** as the only currency. Two administrator-triggered weekly game modes
(**Farming Week** and **PvP Week**) open the markets, bounties and player duels. It is built
with **Polymer**, so vanilla clients see custom block and item models without installing
anything.

- **Mod id:** `luxsmp`
- **Artifact:** `build/libs/luxsmp-core-1.0.0.jar`
- **Environment:** server only (never install on clients)
- **License:** All Rights Reserved

---

## Compatibility

| Component | Version |
|---|---|
| Minecraft | 26.3 (unobfuscated) |
| Java | **25** (required by 26.3) |
| Fabric Loader | 0.20.1 (minimum declared 0.19.3) |
| Fabric API | 0.165.0+26.3 |
| Polymer | 0.18.6+26.3 (`polymer-bundled`) |
| EconomyCraft | 1.10.0_26.3 (Developer API v1) |
| Gradle / Loom | 9.8.0+ / 1.19.3 |

There is no Yarn/mappings dependency: 26.3 ships unobfuscated.

---

## Installation

1. Install a Fabric **26.3** server with **Java 25**.
2. Put these jars in `mods/`:
   - `luxsmp-core-1.0.0.jar`
   - `fabric-api-0.165.0+26.3.jar`
   - `polymer-bundled-0.18.6+26.3.jar` (Polymer is required, not bundled)
   - `economycraft-fabric-1.10.0_26.3.jar`
   - EconomyCraft's own dependencies (Architectury, as required by that release)
3. Start the server once. LuxSMP creates:
   - `config/luxsmp-core/` with nine JSON files (`general`, `machines`, `economy`, `market`,
     `boosts`, `consumables`, `cosmetics`, `lootboxes`, `weekly`).
   - `world/luxsmp-core/` for machine, player, market, weekly mode and duel state plus the
     transaction log.
   - `polymer/resource_pack.zip` — the generated server resource pack.
4. Join with a **vanilla** 26.3 client. Polymer's autohost offers the generated pack; accept it
   to see the custom machine/crate/token models. Autohosting must be enabled explicitly on a
   production server: set `"enabled": true` in `config/polymer/auto-host.json` (Polymer defaults
   it to false outside a development environment), then set `"required": true` there once the
   download works if you want to force the pack. Players can still install
   `polymer/resource_pack.zip` manually. Without the pack the server still works and clients
   see the documented vanilla fallbacks.
5. Edit the JSON files and run `/lux admin reload` (no restart needed). Invalid values are
   reported in the console and keep their defaults; malformed files are backed up as
   `*.broken-<timestamp>` and replaced with defaults.

EconomyCraft is optional to *start* the server, but every purchase is disabled while it is
missing or its API is not ready. The bridge is isolated in `EconomyCraftBridge` and retries
until `EconomyCraftApi.get(server)` succeeds; no second economy or fake balance is created.

---

## Commands and permissions

| Command | Who | Purpose |
|---|---|---|
| `/lux` | players | Main menu |
| `/lux machines` | players | Machine list, purchase and management |
| `/lux market` | players | Rotating black market |
| `/lux crates` | players | Buy crate blocks, see inventory counts and odds |
| `/lux boosts` | players | Buy and inspect boosts |
| `/lux cosmetics` | players | Unlock, equip and preview cosmetics |
| `/lux info` | players | Balance, boosts, crates and home summary |
| `/lux sethome` | players | Set the teleport-token home |
| `/lux bounty` | players | Claimable bounties, claim buttons and the bounty leaderboard |
| `/lux duel` | players | Pick an online opponent for a duel |
| `/lux duel <player>` | players | Build a challenge: money wager, item wager, send |
| `/lux duel accept <player>` | players | Review and accept a challenge (adds your item stake) |
| `/lux duel decline <player>` | players | Decline a challenge |
| `/lux duel cancel` | players | Cancel a challenge or a duel that has not started; stakes are returned |
| `/lux trust <player>` | machine owner | Trust a player on the machine you are looking at (10 blocks) |
| `/lux untrust <player>` | machine owner | Remove trust |
| `/lux admin week` / `week status` | admin | Show the active weekly mode |
| `/lux admin week farming` | admin | Activate Farming Week (stops the previous mode) |
| `/lux admin week pvp` | admin | Activate PvP Week (stops the previous mode) |
| `/lux admin week stop` | admin | Deactivate the current weekly mode |
| `/lux admin reload` | admin | Reload all nine config files |
| `/lux admin give-machine <player> <type> [amount]` | admin | Types: `WOODCUTTER`, `QUARRY`, `GREENHOUSE`, `MOB_COLLECTOR` |
| `/lux admin give-crate <player> <crate> [amount]` | admin | Give placeable crate blocks: `COMMON`, `RARE`, `LEGENDARY` |
| `/lux admin give-cosmetic <player> <id>` | admin | Unlock a cosmetic by config id |
| `/lux admin machine-info` | admin | Inspect the machine you are looking at |
| `/lux admin remove-machine` | admin | Safely remove it and return stored items to the owner |

Admin permission comes from `general.adminPermissionLevel`:
`0` = everyone, `1` = moderator, `2` = gamemaster (default), `3` = admin, `4` = owner.
It is checked with the 26.3 permission API, not numeric op levels.

---

## Features

### Weekly game modes

The new UI is reached from the **Weekly Mode** button in `/lux` or from the commands listed above.
Modes never switch on their own: exactly one may be active, and only an administrator can
start or stop it with `/lux admin week <farming|pvp|stop|status>`. The choice is written to
`world/luxsmp-core/week.json` before it is announced, so a restart comes back in the same mode.
Switching from PvP Week to another mode cancels running duels and refunds both stakes.

| Mode | What it opens |
|---|---|
| `none` | No weekly features. Existing machines stay manageable; all markets are closed. |
| `farming` | Black Market, machine purchases and EconomyCraft's `/shop` |
| `pvp` | Bounties and player duels |

Gating is enforced by the manager and the screens, not by hiding buttons: the Black Market
screen, every market purchase, every machine purchase and the `/shop` server shop all refuse
to run outside Farming Week, and bounty and duel actions refuse to run outside PvP Week.
Existing machines, market stock, balances and player data are never reset by a mode change.

`/shop` is EconomyCraft's **server shop**; `/eco` is its economy hub (balance, transactions,
leaderboards) and stays open in every mode. EconomyCraft's hub also has its own Shop button
that never goes through a command, so the gate closes the shop screens themselves as well as
the command.

**Join banner.** One second after joining, the active mode is drawn in the middle of the
screen: `FARMING WEEK` with `Open: Black Market, Machines & /shop | Closed: Bounties & Duels`,
or `PVP WEEK` with `Open: Bounties & Duels | Closed: Markets & /shop`. Farming Week plays an
experience orb pickup, PvP Week plays an anvil landing. Switching modes replays the banner for
everybody online; with no mode active no banner is shown.

**Bounty name tags.** During PvP Week every player with a bounty carries a floating
`Bounty <amount>` label just above their name tag, updated when the bounty changes and removed
when it is paid, when they leave or when the mode changes. Vanilla cannot rewrite another
player's name tag, so each label is an invisible, silent, invulnerable armour stand that
follows its player. The stand sits inside the player's own hitbox, so it is made unpickable:
attacks and right-clicks aimed at the player pass straight through it as if it were not
there. Labels left behind by a crash are removed on the next start.

### Bounties (PvP Week)

Every player carries an active bounty. Killing a mob or a player raises the killer's own
bounty by the configured value, which makes them a bigger target. Values live in
`weekly.json` (`bounties.entityValues`, keyed by entity id) with `playerKillBounty` for
player kills, so a zombie, a blaze and a warden can all pay differently without a rebuild.
The defaults run from zombie 20 and skeleton 25 through creeper/enderman 60 and blaze 90 up
to wither 1,200, warden 2,000 and player 2,500.

When a player who carries a bounty is killed, that bounty is moved out of their active pool
into a **claimable reward** for the killer; it is never added to the balance automatically.
`/lux bounty` lists every claim with the victim, the amount, the kill source and the time,
plus the total and a leaderboard of the highest active bounties. Claiming validates the
claim, marks it paid and writes it to disk *before* calling EconomyCraft, so a crash or a
disconnect can never pay the same bounty twice. If EconomyCraft is unavailable the claim is
put back.

Exploit protection: self kills and creative/spectator kill credit are ignored, a repeated
death event for the same victim inside 5 seconds is processed once, and the same killer can
only earn a bounty from the same victim once per `playerKillCooldownMinutes` (default 30).

### Player duels (PvP Week)

`/lux duel` opens a list of online players; picking one opens the challenge screen with
money buttons (+/-1,000 by default, +/-10 steps), an item picker that copies stacks from the
inventory into the wager, and **Send Challenge**. The target reviews the terms with
`/lux duel accept <name>`, adds item stakes of their own, and accepts or declines.

A duel moves through `PENDING → ACCEPTED → COUNTDOWN → ACTIVE → FINISHED`, or `CANCELLED`.
Nothing is reserved while a challenge is pending. On accept the mod charges both money
wagers, removes both item stakes, records them and flushes `duels.json` to disk before the
duel can start. The winner is decided by the server from the death event; a disconnect
forfeits an active duel (configurable), and a cancelled challenge, a timeout, a mode stop or a
restart refunds both sides. An ACTIVE duel cannot be cancelled by a participant, so nobody can
refund themselves out of a losing fight. Money and items are paid at most once: the record is durably
marked as paid before the EconomyCraft call. Full item stacks are stored as encoded item
data, so enchantments and other components survive a refund.

Arena teleporting is optional and off by default (`weekly.duels.arena`). When disabled,
duels begin wherever the players are.

### Machines

Four machine types, three levels each, bought from `/lux machines`:

| Machine | Buy | Level 1 | Level 2 | Level 3 |
|---|---:|---|---|---|
| Woodcutter | 5,000 | 12/min · 200 storage · 7,500 upgrade | 24/min · 400 · 15,000 | 48/min · 800 |
| Quarry | 10,000 | 10/min · 250 · 15,000 | 20/min · 500 · 30,000 | 40/min · 1,000 |
| Greenhouse | 7,500 | 14/min · 220 · 10,000 | 28/min · 440 · 20,000 | 56/min · 880 |
| Mob Collector | 9,000 | 8/min · 200 · 12,000 | 16/min · 400 · 24,000 | 32/min · 800 |

- Placement creates a protected machine block; owner and trusted players can open it.
- **Rates are items per minute.** Fresh configs use the same numeric values as before
  (12/min, 10/min, etc.), which is 60× the old per-hour throughput; lower them if you want
  slower production. Existing per-hour configs are migrated to equivalent per-minute values
  (12/h becomes 0.2/min) so their throughput does not change.
- Production is timestamp-based (no BlockEntity, no chunk loading) and credited while offline
  up to `maxOfflineProductionHours` (default 12 h).
- Output is weighted per type (e.g. quarry: cobblestone 40, stone 22, deepslate 15, coal 12,
  raw copper 6, raw iron 3, raw gold 1) and is stored until collected.
- The machine menu exposes Collect, Upgrade (paid through EconomyCraft, or a machine upgrade
  token from crates) and trust information. Anything that does not fit in the inventory is
  queued and delivered on the next join/tick.
- Breaking your own machine returns it as an item and deposits stored output to you or the
  pending-delivery queue. Breaking someone else's is refused.
- `maxMachinesPerPlayer` (default 8) is enforced at purchase. Machine blocks are real server
  blocks; nothing loads chunks in the background.

### Black market

- Ten offers are configured; `offersPerRotation` (default 8) are selected deterministically
  from the wall-clock rotation index, so restarts do not reroll or reset stock.
- Rotation is 168 h by default; stock is persistent and shared by the whole server.
- Reward types: `BOOST`, `CONSUMABLE`, `CRATE`, `COSMETIC`, `MONEY`, `MACHINE_UPGRADE_TOKEN`.
- Purchases go through EconomyCraft; a failed grant refunds the charge when
  `refundOnGrantFailure` is true.

### Boosts

- Default boosts: Mining (Haste I, 30 min, 2,000), Speed (Speed I, 30 min, 1,800),
  Night Vision (45 min, 1,500) and XP (30 min, 2,500, ×1.5 XP).
- Purchases stack up to `maxStackingMinutes` (default 180). Effects refresh while active.
- The XP boost is applied by a Mixin on `Player.giveExperiencePoints`, so it covers every
  vanilla source that funnels through that method (mining, smelting, mobs, fishing, trading,
  bottles). It does not invent XP or touch the economy.
- `xpMultiplier` values above 1.0 are honoured; the strongest active boost wins (they do not
  multiply together).

### Consumables

- **Repair Token** — repairs the held item by `repairFraction` (default 1.0 = full).
- **Teleport Token** — returns to `HOME` (set with `/lux sethome`) or `SPAWN`, with a
  per-token cooldown and optional `blockedWorlds`.
- Tokens are physical items (`luxsmp:repair_token`, `luxsmp:teleport_token`), also granted by
  crates or sold by the market.

### Cosmetics

Nine defaults across five types: `PARTICLE` auras, chat/tab `TITLE` prefixes, `JOIN_EFFECT`,
`KILL_EFFECT` and `VICTORY_EFFECT`. All visuals are sent with vanilla particles and scoreboard
teams, so clients need no mod. Titles are implemented as a scoreboard team prefix; if another
plugin manages teams, test for conflicts. `durationHours > 0` grants a temporary unlock
(default: Shamrock Aura, 72 h). Duplicate cosmetic crate rewards pay `duplicateRefund` coins.

### Crates and loot boxes

| Crate | Price | Pity | Duplicate refund |
|---|---:|---:|---:|
| Common | 2,500 | 10 rolls | 150 |
| Rare | 8,000 | 8 rolls | 400 |
| Legendary | 20,000 | 5 rolls | 1,000 |

- Crates are **placeable blocks**: `luxsmp:crate_common`, `luxsmp:crate_rare` and
  `luxsmp:crate_legendary`. They are real server blocks with Polymer block models, so the
  same block is visible in the world and in the inventory on a vanilla client.
- Place a crate block and right-click it. The screen shows a nine-slot reward line and a
  **Roll** button. Press Roll; the line spins, decelerates, and the reward in the **center
  slot** when it stops is granted. The block is consumed only after the reward is granted
  successfully; closing the screen during the spin cancels the roll and leaves the block in
  the world.
- `/lux crates` is the crate-block shop: it shows how many crate blocks are in your inventory,
  sells more, and opens the exact-odds screen. Opening itself only happens on a placed block.
- All crate sources give placeable blocks: `/lux admin give-crate`, crate purchases, market
  `CRATE` rewards, crate rewards, and hostile-mob drops. A full inventory queues the block and
  delivers it later.
- Pity counters and reward history are per player: the roller's pity is used and the center
  reward is added to their history. A duplicate cosmetic pays `duplicateRefund` through
  EconomyCraft and still consumes the block; if the refund or grant fails, the block is
  returned.
- Stored crate counts from the previous item-based version are converted to crate blocks on
  the next join.
- Hostile mob kills have a 2% chance to drop the configured crate block
  (`lootboxes.gameplayDrops`, hostile-only by default), announced when
  `general.announceCrateDrops` is true.
- Crate blocks are public: any player who can right-click a placed crate can roll it. The
  block is consumed and the reward goes to the player who rolled.

### Economy

All money operations go through EconomyCraft's official Developer API v1:
`EconomyCraftApi.get(server).balances()` with `addMoney`/`removeMoney` and
`MutationSource("luxsmp", reason)`. Withdrawals are charged before granting; failures refund
when configured. Every successful mutation is written to `transactions.jsonl`. There is no
second currency, no balance cache and no direct file access to EconomyCraft's data.
- The main menu's **Server Shop** button closes the LuxSMP menu and runs EconomyCraft's
  `/shop` command for that player, opening EconomyCraft's own shop GUI. It is refused outside
  Farming Week, and during PvP Week it answers
  `The server shop is closed during PvP Week. Come back next week.`

---

## Configuration reference

All files live in `config/luxsmp-core/`. `/lux admin reload` reloads and rewrites them.

| File | Main keys |
|---|---|
| `general.json` | `adminPermissionLevel`, `playSounds`, `menuClickCooldownMs`, `autosaveSeconds`, `resourcePackEnabled`, `announceCrateDrops` |
| `economy.json` | `provider` (`economycraft`), `logTransactions`, `refundOnGrantFailure` |
| `machines.json` | `maxMachinesPerPlayer`, `productionIntervalSeconds`, `maxOfflineProductionHours`, `types` (displayName, icon, purchasePrice, levels[ratePerMinute/storage/upgradeCost], drops[item/weight/amount]) |
| `market.json` | `rotationHours`, `offersPerRotation`, `offers` (id, displayName, icon, rarity, price, stock, enabled, reward{type,id,amount,durationMinutes}) |
| `boosts.json` | `refreshIntervalSeconds`, `maxStackingMinutes`, `boosts` (id, displayName, icon, effect, amplifier, durationMinutes, price, purchasable, xpMultiplier) |
| `consumables.json` | `tokens` (displayName, icon, price, enabled, destinations, blockedWorlds, repairFraction, cooldownSeconds) |
| `cosmetics.json` | `particleIntervalTicks`, `maxParticlesPerEmission`, `cosmetics` (id, displayName, type, icon, particle, title, rarity, price, durationHours, description) |
| `lootboxes.json` | `crates` (displayName, icon, price, guaranteedAfterOpens, duplicateRefund, rewards), `gameplayDrops` (enabled, chance, crate, onlyHostileMobs) |
| `weekly.json` | `bounties` (entityValues per entity id, defaultMobBounty, playerKillBounty, maxBounty, playerKillCooldownMinutes, announceGains, leaderboardSize), `duels` (challengeExpirySeconds, countdownSeconds, maxMoneyWager, moneyStep, forfeitOnDisconnect, maxDuelMinutes, historyLimit, arena{enabled, world, challengerX/Y/Z, targetX/Y/Z, yaw}) |

Notes:

- Market `stock: -1` means unlimited.
- Machine `ratePerMinute` is a double; production is capped by level storage. Existing
  per-hour configs are migrated to equivalent per-minute values on load.
- Cosmetic `type` must be one of `PARTICLE`, `TITLE`, `JOIN_EFFECT`, `KILL_EFFECT`,
  `VICTORY_EFFECT`.
- Crate rewards use `weight` (positive) and `guaranteed` (boolean); a crate using
  `guaranteedAfterOpens` must contain at least one guaranteed reward.
- Set `general.resourcePackEnabled` to `false` to skip Polymer model requests and pack assets
  entirely (vanilla fallbacks only).
- `weekly.bounties.entityValues` is matched against the victim's entity type id. Entities that
  are not listed pay `defaultMobBounty`, which ships as `0` so unlisted mobs are not farmable.
- `weekly.duels.arena.enabled` is `false` by default: duels then run at the players' current
  positions. Set the world and both points to teleport duelists to a fixed arena.

---

## Persistence

| Path | Contents |
|---|---|
| `world/luxsmp-core/machines.json` | Machine records: id, type, owner, trusted, dimension/pos, level, storage, timestamps, active |
| `world/luxsmp-core/players.json` | Homes, boosts, owned/equipped cosmetics, legacy crate counters (migrated to blocks on join), pity counters, history, pending deliveries, active bounty, claimable/claimed bounties, per-victim kill cooldowns |
| `world/luxsmp-core/market.json` | Rotation index/start and per-offer stock and sold totals |
| `world/luxsmp-core/week.json` | Active weekly mode, activation time and the admin who started it |
| `world/luxsmp-core/duels.json` | Pending/running duels with both money wagers and encoded item stakes, plus finished/cancelled duel history |
| `world/luxsmp-core/transactions.jsonl` | Append-only successful economy mutations |

Writes are atomic (temp file + move) and debounced on an async writer, with autosave every
`autosaveSeconds` and a final flush on server stop. Transactions that must never be lost or
replayed (mode switches, bounty claims, duel reservations, payouts and refunds) bypass the
debounce and are written synchronously first. Machine state is keyed by dimension +
block position and never forces a chunk to load. If a machine block disappears while its
chunk is loaded, the record is deactivated and logged.

---

## Polymer, resource pack and texture replacement

The mod registers real blocks/items on the server, but implements Polymer's
`PolymerBlock`/`PolymerItem`. Clients are sent a vanilla block state mapping plus a generated
resource pack, so **no client mod is needed**.

- On startup Polymer builds `polymer/resource_pack.zip` (Polymer autohost serves it to joining
  players). Current build: **17 models + 17 textures** under `assets/luxsmp/`.
- Block models: `assets/luxsmp/models/block/<woodcutter|quarry|greenhouse|mob_collector|crate_common|crate_rare|crate_legendary>.json`
  - The greenhouse uses a custom 3D Blockbench model built from vanilla glass, oak planks,
    moist farmland, wheat and hopper textures. Its block model is not a cube and does not use
    `textures/block/greenhouse.png`.
- Item models: `assets/luxsmp/models/item/<id>.json`
- Textures: `assets/luxsmp/textures/block/<id>.png` and
  `assets/luxsmp/textures/item/<id>.png`
- The block model id requested from Polymer is `luxsmp:block/<block id>` for both machine and
  crate blocks; item models use `luxsmp:item/<item id>`.

### Replacing textures

1. Replace the PNG at the same path and keep the file name:
   - cube machine blocks: `src/main/resources/assets/luxsmp/textures/block/<machine>.png`
   - crate blocks: `src/main/resources/assets/luxsmp/textures/block/crate_<common|rare|legendary>.png`
   - inventory items/crates/tokens: `src/main/resources/assets/luxsmp/textures/item/<id>.png`
   - The greenhouse is the exception: its 3D model references vanilla textures, so changing
     `textures/block/greenhouse.png` does not change the placed block. Edit the texture
     references in `models/block/greenhouse.json` if you want to use your own texture there.
   - `tools/generate_assets.py` regenerates the shipped cube placeholders. It deliberately
     leaves the hand-authored greenhouse model and texture untouched.
2. Keep the existing model JSONs (or edit them for custom geometry); 16×16, 32×32 or higher
   PNGs work.
3. Rebuild (`gradle build`), replace the jar in `mods/`, restart the server.
4. Delete `polymer/resource_pack.zip` if you want to force a clean regeneration; otherwise
   Polymer regenerates when the asset set changes. Players receive the new pack on their next
   join (the pack prompt may reappear).
5. If a player declines the pack, the server falls back to:
   - Woodcutter → barrel, Quarry → stonecutter, Greenhouse → moss block, Mob Collector → spawner
   - Crates → chest / ender chest / beacon; repair token → anvil; teleport token → ender pearl;
     upgrade token → netherite ingot.

Quick local test without rebuilding: edit the PNG inside `polymer/resource_pack.zip`, then
have the client re-download it (restart or re-accept). This is for iteration only; keep the
source assets as the source of truth.

---

## Build from source

Requirements: **JDK 25** and **Gradle 9.8+** (Loom 1.19.3 requires it). The repository uses a
local copy of the EconomyCraft jar for compilation only:

```
libs/economycraft-fabric-1.10.0_26.3.jar
```

It is not redistributed and is never bundled into the output jar. Both Polymer and
EconomyCraft are `compileOnly`; the server provides them at runtime.

```bash
export JAVA_HOME=/path/to/jdk-25
gradle build          # or: gradle build --no-configuration-cache
```

Outputs:

- `build/libs/luxsmp-core-1.0.0.jar` (the mod; ~300 KiB)
- `build/libs/luxsmp-core-1.0.0-sources.jar`

Development server (downloads 26.3, Fabric API and the test mods into `run/`):

```bash
gradle runServer
```

`run/` and `build/` are disposable and git-ignored.

---

## Verification performed

On 2026-11-03, with the pinned toolchain above:

- `gradle build` — **BUILD SUCCESSFUL**. 15 JUnit 5 tests, 0 failures, 0 errors
  (`ProductionMathTest`, `WeightedTableTest`, `ConfigDefaultsTest`).
- `gradle runServer` on Minecraft 26.3 — server reached `Done`, LuxSMP logged
  `LuxSMP Core ready: 0 machines, 8 market offers, 9 cosmetics`.
- EconomyCraft bridge logged `Using EconomyCraft Developer API v1 for all LuxSMP transactions`;
  EconomyCraft auto-priced all 10 LuxSMP items on first start.
- Polymer reported `Resource pack created successfully!`; the generated pack contained all
  17 model files and 17 texture files under `assets/luxsmp/`, including the three crate
  block models and textures, and LuxSMP logged that its assets were registered with the
  builder.
- All three crate block ids registered and placed in a force-loaded chunk:
  `setblock 0 100 0 luxsmp:crate_common`, `setblock 1 100 0 luxsmp:crate_rare` and
  `setblock 2 100 0 luxsmp:crate_legendary` each returned `Changed the block...`;
  `execute if block 0 100 0 luxsmp:crate_common run say crate_common_ok` produced
  `crate_common_ok`.
- `/lux admin reload` (RCON, console source) returned `LuxSMP configuration reloaded.`
  The legacy machine config migrated from `ratePerHour` to `ratePerMinute` and preserved
  throughput (12/h became 0.2/min).
- `help eco` listed `/eco [menu]`, confirming EconomyCraft's economy hub; the server shop
  itself is the separate `/shop` command that the main-menu Server Shop button dispatches.
- `help lux` listed the complete command tree; console `/lux` correctly answered
  `A player is required to run this command here`.
- Machine math is covered by unit tests (credited production on a per-minute basis, storage
  caps, weighted picks).

**Not executed in this environment:** actual client GUI click-through (no Minecraft client was
available), the crate block roll/spin GUI, the Server Shop button click itself, visual
inspection of the generated textures, live EconomyCraft balance mutations, and XP-boost gain
measurements. The Mixin loaded without errors and the API bridge initialised, but those flows
should be smoke-tested on a staging server with a real client and a funded account before
production rollout.

### Weekly modes, bounties and duels (2026-11-26)

- `gradle build` — **BUILD SUCCESSFUL**, 22 JUnit 5 tests, 0 failures, 0 errors. The new
  `WeeklyFeatureTest` covers mode parsing, every duel state, the shipped bounty table ordering
  (zombie < skeleton < creeper ≤ enderman < blaze < wither < warden < player), unlisted mobs
  paying nothing, and validation of bad bounty/duel values.
- `gradle runServer` on Minecraft 26.3 — clean start (`Done`), no errors or exceptions logged.
  LuxSMP logged `Duel manager ready: 0 open duel(s), 0 in history` and created
  `config/luxsmp-core/weekly.json` with the documented defaults.
- `/lux admin week status`, `farming`, `pvp`, `stop`, `status` were run from the server console.
  Each printed the expected confirmation, and `farming → pvp` announced `Farming Week has
  ended.` before `PvP Week is now active`.
- Restart recovery: after activating PvP Week and stopping the server, the next start logged
  `Weekly mode restored: PvP Week (activated by console)` and `week.json` still held `PVP`.
  `duels.json` was created with empty `duels`/`history` lists.
- `help lux` listed `/lux [bounty]`, `/lux [duel] [accept|decline|cancel|<player>]` and
  `/lux [admin] [week|reload|give-machine|...]`; console `/lux bounty` and `/lux duel`
  correctly answered `A player is required to run this command here`.

**Not executed for these features:** the bounty and duel screens were not clicked through with
real clients, and no live kill/bounty claim, duel wager, prize payout or refund was executed
with two players. Those flows are covered by code review and state-machine tests, not by an
end-to-end run, so smoke-test them on a staging server before rollout.

### Shop gate, join banner and bounty labels (2026-11-26)

- `gradle build` — **BUILD SUCCESSFUL**, 22 tests, 0 failures.
- `/shop` from the server console with **PvP Week** active answered
  `The server shop is closed during PvP Week. Come back next week.` With **Farming Week**
  active the same command reached EconomyCraft and answered
  `A player is required to run this command here`, which proves the gate opens again.
- The EconomyCraft mixin was confirmed applied, not merely loaded: the transformed
  `ShopUi` class contains three injected `ShopGate.blocked(...)` checks — one in each of
  `open(ServerPlayer, EconomyManager)`, `open(ServerPlayer, EconomyManager, String)` and
  `openSearch(ServerPlayer, EconomyManager, String)` — so the Shop button inside `/eco` is
  closed as well as the command.
- Full start/stop cycle with no Mixin errors and no exceptions; the leftover-label sweep ran
  across all three dimensions and found nothing to remove.
- The bounty-label pick mixin was confirmed applied, not merely loaded: with
  `-Dmixin.debug.export=true` the transformed `Entity#isPickable` calls the injected handler,
  which returns `false` for an `ArmorStand` tagged `luxsmp_bounty_label`, so a label can never be
  the crosshair target of a player's attack or right-click.

**Not executed:** the join banner, its farming/pvp sounds and the floating bounty label were
not seen on a client (no Minecraft client or second account in this environment). The packets
and entities are built from APIs the server already uses and the server ran a complete
start/stop cycle without errors, but the visual result still needs a look on staging.

---

## Known limitations

- **Minecraft 26.3 only.** No backward port is included.
- **EconomyCraft only.** Paid features require `economycraft` 1.10.0_26.3 and its API v1; if the
  mod or API is missing, purchases are refused rather than becoming free.
- **No BlockEntity.** Machine state lives in JSON keyed by dimension + position. Removing a
  machine block outside the mod leaves a record until an admin removes it; there is no
  automatic chunk loading or offline ticking.
- **Time-based production** assumes a stable server clock; large clock jumps or restored
  backups can affect credited time. Offline credit is capped (12 h default).
- **Resource pack dependent visuals.** Declining the pack shows the documented vanilla
  fallbacks; custom models/textures require accepting it. Packs are generated by Polymer, not
  shipped as a static zip.
- **Titles use scoreboard teams**, which can conflict with other team/prefix plugins.
- **Cosmetics are server-side effects only** (particles and prefixes); no custom skins, models
  or sounds are added.
- **Market rotation is global and wall-clock based**; it is not per-player and there is no
  cross-server synchronisation. Files are per-world, so multi-server setups need external
  coordination.
- **JSON storage** is designed for a single SMP process; do not run two servers against the
  same `world/` directory.
- **Crate blocks are public.** There is no block-owner record: anyone who can right-click a
  placed crate can roll it, and the reward goes to the roller. Add a placement-owner record
  if crates must be private.
- **Crate blocks have no BlockEntity.** Breaking a crate returns the block item to a player;
  explosions/pistons can destroy it without a drop. An open spin screen is cancelled by a
  restart or disconnect and leaves the block in place.
- **The server shop is EconomyCraft's `/shop` command.** If another plugin removes or
  overrides it, the button reports that the shop is unavailable. The gateway that closes
  EconomyCraft's shop screens is a mixin in an optional configuration, so a server without
  EconomyCraft still boots; on a build where that mixin cannot apply, `/shop` is still refused
  by the command gate, but EconomyCraft's own Shop button inside `/eco` would not be.
- **XP Mixin** modifies `Player.giveExperiencePoints`; another mod that also modifies the same
  method can conflict or stack unexpectedly.
- **GUI flows were not click-tested** in this environment; see the verification notes above.
- **Weekly mode gates are absolute.** Outside Farming Week the Black Market, machine purchases
  and the EconomyCraft server shop refuse to open; outside PvP Week bounties cannot be claimed
  and duels cannot start. Existing machines stay manageable, and claims stay stored, so
  nothing is lost — but a claim can only be paid while PvP Week is (re)activated.
- **Duel payouts are at-most-once.** The duel record is durably marked as paid before the
  EconomyCraft deposit, so a crash in that window can lose a payout rather than duplicate it.
  This is deliberate: the mod never pays a stake twice.
- **Weekly mode changes do not repaint an already-open chest screen.** Screens read the live
  mode on open and after every click; reopen `/lux` to see a new mode immediately.
- **Bounty leaderboard is name-based.** It uses the last name stored for each player, so it can
  show an old name until that player next joins.
- **Bounty labels are entities.** Each floating label is an invisible armour stand, because a
  vanilla server cannot rewrite another player's name tag. It has no visible model, cannot be
  damaged and is never pickable, so it never takes that player's attacks or clicks, but it is a
  real entity: `/kill @e`, entity-clearing plugins or other mods that remove entities will delete
  labels, and they reappear on the next tick. Labels are also saved with the
  world for the instant before shutdown removes them, which is why they are swept at start.
