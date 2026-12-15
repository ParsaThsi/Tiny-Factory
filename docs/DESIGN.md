# Tiny Factory — Game Design Document

*Working title. Version 0.3, 2026-12-11. Adds the secret magical side: night contracts, the inspector and daily specials.*

## 1. Pitch

A first-person factory game. You start alone in a small, empty factory unit with a workbench and an order computer. You order parts, carry the boxes in, and assemble products by hand to fill each day's contracts. Leveling up unlocks machines that take over the work: first a moderate T1 assembler, then a fast T2, and later conveyor belts and part-making machines, until the factory runs itself.

**The twist:** the workshop is a front. By day you make ordinary electronics. After hours, shady clients send suspicious orders for **magical items**, which pay far more but must be built fast and kept hidden. A safety inspector visits now and then, and anything magical left in the open gets you fined. Three strikes and the factory is shut down.

## 2. Design pillars

1. **Do it by hand first, then automate it.** Every product starts as manual work at the workstation. Automation is the reward.
2. **Physical logistics.** Everything arrives in boxes that you carry and unpack. Running out of stock is the main problem to manage.
3. **Parts are reused.** A small set of parts combines into many products, so every unlock is useful in several places.
4. **Days give structure.** Each day has contracts, a deadline and a summary with rewards and unlocks.
5. **Something to hide.** The magical side adds risk, story and tension to the factory routine.
6. **Small and finished beats big and broken.**

## 3. Core loop

**Each day:**
```
08:00  Read today's contracts on the computer
       Order parts -> boxes arrive at the loading door
       Carry boxes -> restock the workstation / machines
       Assemble by hand, or collect from machines
       Pack finished products -> carry to the shipping dock
18:00  Day ends -> summary: money, XP, level up, new unlocks
```

**Across the game, each product goes through three stages:**
```
Manual (workstation)  ->  Assembler T1 (moderate, stocked by hand)  ->  Assembler T2 (fast)
                                                   later: belts + hoppers move items for you
```

## 4. Controls (keyboard and mouse)

| Input | Action |
|---|---|
| WASD / mouse | Walk / look |
| Shift | Sprint |
| E | Interact with what you're looking at: pick up a box, use the computer, restock a machine, assemble at the workstation, collect output |
| Q | Put down / drop the box you're holding |
| R | Rotate a machine while placing it |
| B | Place mode for machines you've bought (later) |
| Tab | Day info: clock, contracts, money |
| Esc | Pause menu |

Everything is based on **looking at something and pressing E**, with a short prompt under the crosshair (e.g. "E: Restock Workstation (Gear x8)").

## 5. Stations and objects

| Object | Unlock | What it does |
|---|---|---|
| **Order Computer** | Start | Contracts and Shop tabs, used with the mouse. Shop: - / + set how many of each part (Shift: by 10, up to 30 per part), a cart with the total, and Checkout (all or nothing). Only parts for unlocked products can be bought; the rest show the level that unlocks them |
| **Loading Door** | Start | Ordered boxes appear here after a short delay (10–20 s) |
| **Box** | — | Holds up to 10 of one item: an order of 8 arrives as one box of 8, 23 as boxes of 10, 10 and 3. Carry one at a time. Press E on a station to unload into it; leftovers stay in the box. Empty boxes go in the bin |
| **Workstation** | Start | Manual assembly (section 6). Has a part tray for each part of the selected product |
| **Shipping Area** | Start | A pallet by the loading door. Press E while holding a box of finished products to ship it and get paid |
| **Trash Bin** | Start | Throw away empty boxes |
| **Assembler T1** | Level 2 | Stocked by hand, assembles any unlocked product at moderate speed |
| **Storage Locker** | Level 1, $150 | A closed steel locker holding 8 boxes out of sight (where magical items get hidden from the inspector in M6). Arrives as a packed crate; until placement exists (M7) pressing E on the crate sets it up by the right wall |
| **Input Hopper + Conveyor Belt** | Level 4 | Unpack a box into a hopper; belts carry items between machines and into a shipping dock (paid automatically) |
| **3D Printer** | Level 4 | Makes plastic parts from cheap filament |
| **Metal Press** | Level 5 | Makes metal frames from steel sheet |
| **Assembler T2** | Level 6 | Same as T1, about twice as fast, with bigger buffers |

Bought machines arrive as a large crate at the loading door. Carry it and place it on the floor grid using a ghost preview (green = OK, red = blocked).

## 6. Manual assembly (the workstation)

1. **Pick a product** on the workstation's small screen, e.g. Desk Fan.
2. **The workstation shows its recipe:** one main component plus 2–3 attachments, each with its own tray.
3. **Restock the trays** by pressing E on the workstation while holding a box.
4. **Assemble at the bench:** press E on the bench with empty hands to step up to it. The camera moves to a close-up of the table and the mouse cursor appears (like the packing station in Schedule 1). Drag the main component from its tray onto the work mat, then drag each attachment onto its see-through outline, in any order. E or Esc steps back.
5. **Pack it:** drag the finished product into the output crate (up to 10). Back on the factory floor, press E on the crate to take the products out as a box, then carry it to the shipping area.

A practised player makes a 3-part product in about 5 seconds by hand. A T1 assembler takes 12 seconds per product but needs no player. A T2 takes 6 seconds.

**Machines work the same way:** finished products go into an output crate (10) in front of the machine. A full crate stops the machine until the player empties it, unless a belt or shipping dock sits in front (level 4+).

You can switch the workstation to another product on its screen when nothing is half-built and its crate is empty. Parts already in the trays stay there.

## 7. Items

### Parts (ordered from the computer in boxes of 10)
| Part | Box price | Later made by |
|---|---|---|
| Plastic Casing | $60 | 3D Printer (from filament) |
| Stand Base | $40 | 3D Printer |
| Hinge | $30 | 3D Printer |
| Rubber Pad | $20 | — |
| Fan Blades | $40 | 3D Printer |
| Gear | $50 | 3D Printer |
| Circuit Board | $100 | — |
| Battery | $80 | — |
| LED | $50 | — |
| Motor | $150 | — |
| Metal Frame | $90 | Metal Press (from steel sheet) |
| Car Chassis | $70 | 3D Printer |

### Raw materials (from Level 4)
| Material | Box price | Makes |
|---|---|---|
| Plastic Filament | $25 | Plastic parts, via the 3D printer |
| Steel Sheet | $45 | Metal frames, via the metal press |

### Products (main component + attachments)
| Product | Level | Main component | Attachments | Base price |
|---|---|---|---|---|
| Phone Stand | 1 | Stand Base | Hinge, Rubber Pad | $15 |
| Remote Control | 1 | Plastic Casing | Circuit Board, Battery | $35 |
| Desk Fan | 2 | Plastic Casing | Motor, Fan Blades | $45 |
| Desk Lamp | 3 | Metal Frame | LED, Circuit Board | $40 |
| RC Car | 5 | Car Chassis | Motor, Battery, Circuit Board | $80 |
| Power Drill | 6 | Metal Frame | Motor, Battery, Gear | $85 |

Reuse: Plastic Casing goes into 2 products, Circuit Board into 3, Battery into 3, Motor into 3.

## 8. Days, contracts and progression

*M5 content confirmed with the user on 2026-12-11.*

### The day
- Runs from **08:00 to 18:00** on an in-game clock. One in-game hour is one real minute, so a day is **10 real minutes**.
- You can **clock out early** at the time clock by the door.
- The clock is always visible in the corner of the screen.
- Boxes, crates and stock stay where they are overnight. Parts ordered late arrive the next morning.

### Contracts
- Each morning the computer offers **3 contracts** on a Contracts tab, for example: "Deliver 8 Phone Stands by 18:00. Reward $180 + 24 XP."
- Accept as many as you think you can finish.
- **Reward = quantity × base price × 1.5**, rounded to $5. **XP per product:** Phone Stand 3, Remote Control 6, Desk Fan 8, Desk Lamp 8 (tunable).
- Shipping counts toward the oldest open contract for that product. The contract pays its reward when it's complete.
- **Failed contracts** (not done by 18:00) simply give no reward and no XP.
- Products shipped with no matching contract sell at **full base price**.

### Daily special
- Each morning one unlocked product is the special: it earns **+50% everywhere today**, in free sales and in contract rewards. Specials start on day 2 (day 1 is a learning day, like rent).

### End-of-day summary
Income, spending, rent, contracts done or failed, XP gained, and level-ups with their unlocks.

### Levels
| Level | XP needed | Unlocks |
|---|---|---|
| 1 | 0 | Workstation, Phone Stand, Remote Control |
| 2 | 100 | **Assembler T1**, Desk Fan |
| 3 | 250 | Desk Lamp, second Workstation |
| 4 | 450 | Conveyor Belt, Input Hopper, 3D Printer, Plastic Filament |
| 5 | 700 | RC Car, Metal Press, Steel Sheet, bigger building (Workshop) |
| 6 | 1000 | **Assembler T2**, Power Drill, Fast Belt |

Levels unlock *what you can buy*. Money is still needed to buy it.
Until buying machines arrives (M7), reaching level 2 places a free Assembler T1 in the factory. At level 1 everything is assembled by hand.

### Money
- Start with **$300**.
- Parts cost money, products and contracts pay money.
- **Rising rent**, charged each evening: day 1 is free, then **$50** for days 2–4, **$100** for days 5–7, **$150** for days 8–10, and so on (+$50 every 3 days). Better products and bigger contracts keep income growing with it.
- Rent is charged even if it takes you below $0. **Ending two days in a row in debt loses the run.**

## 8b. The secret side: magic after hours

*Decided 2026-12-11. The exact magical items are not chosen yet; they get confirmed when their milestone starts.*

### Daily special (an event)
- Each morning the computer announces one **special item** that earns +50% today (see section 8).
- Sometimes the special is a magical item: a big payout, but it has to be made and shipped in secret.

### Suspicious contracts (an event)
- Some evenings, after 18:00, an anonymous email arrives on the computer, e.g. *"3 Ember Daggers. Back door. 21:00. Tell no one."*
- **Optional:** accept or ignore. Ignoring costs nothing (ignoring many in a row may mean fewer offers).
- Accepting starts a **night shift** with a short deadline (about 3 real minutes): the lights dim, a box of strange glowing parts appears at the back door, you assemble at the bench and ship through a hidden drop at the back door.
- Pays much more than day work. Completing them builds **Arcane reputation**, which unlocks new magical recipes (a second, secret progression track).

### The inspector
- **Warning:** a knock at the door and a message about 30 seconds before he arrives.
- He **walks a fixed route** through the factory and stops at each station (the bench, machine crates, the shelves, the floor by the loading door).
- At each stop he checks for anything magical in the open: parts on the bench, magical items in a crate, glowing boxes on the floor.
- The player races ahead to hide things in a **locked cabinet**.
- **Caught:** a fine and the magical items are confiscated. **Three times caught and the run is lost** (the factory is shut down).
- Proposed: inspections get more likely the more magical work you do, so taking every night job is risky.

## 9. Simulation rules

- The simulation runs at a fixed **20 ticks per second** in the pure-Java `core` module, with no engine code, and is unit tested.
- **Already built in M2:** data-driven items, recipes and machines; processing machines with input and output buffers; belts, hoppers and docks; IDLE/WORKING/BLOCKED states.
- **To add:**
  - The game clock, contracts, XP and unlocks
- The in-game clock runs on the same ticks, so a day is fully testable in code.

## 10. Art and audio

- **Style:** clean low-poly 3D with flat colors and a modern industrial look: concrete floor, metal shelving, safety-yellow floor lines, cardboard boxes.
- **Sources:** free low-poly asset packs with permissive licenses (e.g. CC0 packs from Kenney or Quaternius), with every asset's license recorded in `assets/CREDITS.md`. Format: glTF (`.glb`).
- **Made in-house:** UI, icons, part models from simple shapes, status lights.
- **Audio:** free CC0 sound effects (box thud, screwdriver whirr, printer, register "ka-ching" on shipping) and one quiet background loop.

## 11. Technical architecture

| Area | Choice |
|---|---|
| Language | Java 21 (LTS) |
| Build | Maven multi-module, Maven Wrapper |
| 3D engine | jMonkeyEngine 3.8 (LWJGL3) |
| Player | Custom first-person controller with grid collision |
| Interaction | Raycast from the crosshair; objects implement an `Interactable` interface |
| UI | jME GUI node for the HUD; Lemur for the computer and summary screens |
| Data | Items, recipes, machines, levels and contract templates in JSON (Jackson) |
| Saves | JSON save file in the user's home folder (one save per day) |
| Tests | JUnit 5 on the `core` module |
| Packaging | maven-shade-plugin → `jpackage` (Windows `.exe` with bundled Java) |

## 12. Scope

### MVP (resume version)
- Order computer, boxes and deliveries, carrying and restocking
- Workstation with manual assembly
- Shipping dock, money
- Days, contracts, XP, levels 1–3 (Phone Stand, Remote, Desk Fan, Desk Lamp), daily specials
- Suspicious night contracts (a first set of magical items), the inspector, three strikes
- Assembler T1, placed with the ghost preview
- Save and load, main menu, a Windows build

### Full version (Steam)
- Levels 4–6: belts and hoppers, 3D printer and press, Assembler T2
- Bigger buildings, RC Car and Power Drill
- Visual and audio polish, settings, achievements

## 13. Milestones

| # | Goal | Done when | Status |
|---|---|---|---|
| M0 | Setup | Maven project builds, window opens | ✅ |
| M1 | Walk around | Factory room, first-person controls, collision | ✅ |
| M2 | Simulation core | Data-driven machines, belts and recipes with tests | ✅ |
| M3 | Interaction and boxes | Look at objects and press E; order computer; boxes arrive at the door; carry, drop and restock | ✅ |
| M4 | Workstation and shipping | Manual assembly steps, output crates, shipping area, money | ✅ |
| M5 | Days and contracts | Clock, contracts, day summary, XP, levels, unlocks, daily special | ✅ |
| M6 | Night shift and inspector | Suspicious night contracts, first magical items, back-door drop, inspector route, locked cabinet, fines and three strikes | |
| M7 | Automation and placement | Machines and equipment (Assembler T1, lockers) are bought and arrive packed in a crate. Using the crate shows a highlighted ghost of the space it will take (green = fits, red = blocked), with rotation (R), then places it. Lockers move to this system too | |
| — | Visual slice | Lighting, ceiling, first real models (incl. the magical look), sounds, README screenshots | |
| M8 | Save and ship | Save/load, menus, Windows `.exe` | |
| M9+ | Full version | Belts/hoppers, printer/press, T2, bigger buildings, more magical items | |

**Time:** M5–M8 is roughly 14–18 sessions. That's longer than the original 2–3 week plan, because hand assembly, boxes, days and the secret side add a lot of game. The MVP is still a complete, playable loop.

## 14. Risks

| Risk | Mitigation |
|---|---|
| Scope grew with days, boxes and manual assembly | Levels 1–3 only for the MVP; belts and T2 wait for the full version |
| Carrying boxes can feel tedious | Big boxes (10 items), fast unloading, storage near stations; automation removes it later |
| Balance (prices, speeds, XP) | All numbers in JSON; a test plays a simulated day to check a day is winnable |
| Inspector NPC (walking, checking) adds AI work | Fixed route and station-by-station checks, no vision cones or pathfinding |
| New to game dev | Game logic stays plain Java with tests; engine code is explained as it's written |

## 15. Open questions

- Final game name (check Steam for conflicts before making a store page)
- Whether some contracts should span several days
- ~~Theme~~ **Decided:** a normal electronics workshop that secretly makes magical items (section 8b)
- Which magical items, parts and recipes (decide at M6)
- Night-shift deadline length and fine amounts (tune during M5/M6)
- Whether the day products stay electronics or get a light magical flavour too
