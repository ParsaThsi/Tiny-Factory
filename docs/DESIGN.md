# Tiny Factory — Game Design Document

*Working title. Version 0.1, 2026-12-10.*

## 1. Pitch

A first-person factory builder. You start in a small, empty factory unit. You order materials, parts and machines from a supplier terminal, place 3D printers, presses, assemblers and conveyor belts, and turn raw materials into modern products for customer contracts. Profits buy higher-tier machines, more automation and bigger factory buildings.

## 2. Design pillars

1. **Hands-on first, automated later.** Early on you carry crates and feed machines by hand. Belts and upgrades gradually take that work off you.
2. **Parts are reused.** A small set of parts combines into many products, so every new machine opens up several recipes.
3. **Always something to order next.** The supplier catalog is the progression system: new parts, new machines, new buildings.
4. **Small and finished beats big and broken.** Scope is cut to what can ship in 2–3 weeks.

## 3. Core loop

```
Take a contract  →  Order materials  →  Build/adjust production line
      ↑                                              ↓
Unlock catalog items  ←  Earn money + reputation  ←  Ship products
```

## 4. Controls (keyboard and mouse)

| Input | Action |
|---|---|
| WASD / mouse | Walk / look |
| Left click | Place machine (build mode) / pick up crate |
| Right click | Drop crate / cancel |
| E | Interact: open machine, use terminal, feed a machine |
| B | Toggle build mode (catalog of owned machines) |
| R | Rotate machine being placed |
| X | Pick up / remove placed machine (refund to inventory) |
| Tab | Open the supplier / contracts terminal |
| Esc | Pause menu |

**Placement:** the floor is a grid of 1 m tiles. In build mode, a transparent "ghost" of the machine snaps to the tile you are looking at. It turns green when valid and red when blocked. This keeps the first-person feel while the simulation stays on a simple grid.

## 5. Items

### Materials (ordered from the supplier)
| Item | Cost | Notes |
|---|---|---|
| Plastic Filament | $4 | Feeds the 3D printer |
| Steel Sheet | $6 | Feeds the metal press |
| Copper Wire | $5 | Used in motors |
| Circuit Board | $12 | Electronics; unlocked at Rep 2 |
| Battery | $10 | Cordless products; unlocked at Rep 3 |

### Parts (made in the factory, reused across recipes)
| Part | Made by | From |
|---|---|---|
| Plastic Casing | 3D Printer | 1 Plastic Filament |
| Gear | 3D Printer | 1 Plastic Filament |
| Metal Frame | Metal Press | 1 Steel Sheet |
| Motor | Assembler | Gear + Copper Wire |

### Products (sold to contracts)
| Product | Recipe | Machine | Base price |
|---|---|---|---|
| Phone Stand | Plastic Casing | 3D Printer (direct) | $12 |
| Remote Control | Plastic Casing + Circuit Board | Assembler | $40 |
| Desk Fan | Motor + Plastic Casing | Assembler | $45 |
| Power Drill | Motor + Metal Frame + Battery | Assembler XL | $95 |
| RC Car | Motor + Plastic Casing + Battery | Assembler XL | $90 |

Reuse: **Plastic Casing** appears in 4 products, **Motor** in 3, and **Gear** feeds every Motor.

## 6. Machines

| Machine | Tier | Price | Inputs → Outputs | Speed |
|---|---|---|---|---|
| Input Hopper | 1 | $50 | Delivered crate → items onto belt | 1 item / 1 s |
| Conveyor Belt | 1 | $5 per tile | Moves items 1 tile | 1 tile / s |
| 3D Printer | 1 | $200 | 1 input → 1 output, recipe chosen by player | 4 s |
| Metal Press | 1 | $300 | Steel Sheet → Metal Frame | 3 s |
| Assembler | 1 | $400 | 2 inputs → 1 output | 5 s |
| Shipping Dock | 1 | free (starter) | Products → money for active contracts | instant |
| Splitter / Merger | 2 | $40 | Route items between belts | — |
| Fast Belt | 2 | $12 per tile | Moves items 1 tile | 2 tiles / s |
| Printer Pro | 2 | $900 | Same as 3D Printer | 2 s |
| Assembler XL | 2 | $1,200 | 3 inputs → 1 output | 5 s |
| Auto-Order Hopper | 3 | $2,000 | Re-orders its material automatically when low | — |

Every machine has: a grid size (1×1 or 2×2), a facing direction, input sides, one output side, a small input buffer (5 items) and an output buffer (5 items). If the output is blocked, the machine stops and shows a warning light.

## 7. Progression

- **Money:** earned from contracts, spent on materials, machines and buildings.
- **Reputation (Rep 1–5):** rises as contracts are completed. Each level unlocks new catalog items (materials, machines, contract types).
- **Contracts:** "Deliver 20 Desk Fans within 10 minutes for $1,100." Three are offered at a time; harder ones pay more. Products shipped with no contract sell at 50% of base price.
- **Deliveries:** ordered items arrive as crates at the loading door after a short delay (10–20 s). Early game you carry crates to machines by hand. The Input Hopper and belts automate that.
- **Factory buildings:**
  1. **Garage Unit**, 10 × 8 tiles (start)
  2. **Workshop**, 18 × 12 tiles: $5,000, Rep 3
  3. **Production Plant**, 30 × 20 tiles: $25,000, Rep 5 (post-MVP)

## 8. Simulation rules

- The simulation runs at a fixed **20 ticks per second**, independent of frame rate.
- All factory logic lives in a pure-Java `core` module with **no engine code**, so it can be unit tested.
- Belts hold up to 2 items per tile and push items toward their facing direction. An item moves onto the next tile only if there's space.
- Machines pull from their input sides, process for N ticks and push to their output side.
- Items on belts are only visual copies of the simulation state; the renderer reads the state each frame and interpolates positions smoothly.

## 9. Art and audio

- **Style:** clean low-poly 3D with bright, flat colors and a modern industrial look (concrete floor, metal shelving, safety-yellow lines).
- **Sources:** free low-poly asset packs with permissive licenses (e.g., CC0 packs from Kenney or Quaternius). Record the license of every asset in `assets/CREDITS.md`. Use the glTF (`.glb`) format.
- **Made in-house:** UI, icons, colored item models (simple shapes), machine status lights.
- **Audio:** free CC0 sound effects (belt hum, printer whir, ka-ching on sale) and one quiet background loop.

## 10. Technical architecture

| Area | Choice |
|---|---|
| Language | Java 21 (LTS) |
| Build | Maven, multi-module (Gradle if Maven becomes a problem) |
| 3D engine | jMonkeyEngine 3 (Java 3D engine, LWJGL3 backend, glTF loading) |
| Player movement | Custom first-person controller with grid-based collision (no physics library in the MVP) |
| UI | jME GUI node + Lemur UI library |
| Data | Items, recipes and machines in JSON (Jackson) |
| Saves | JSON save file in the user's home folder |
| Tests | JUnit 5 on the `core` module |
| Packaging | maven-shade-plugin (fat JAR) → `jpackage` (Windows `.exe` with bundled Java) |
| Steam (later) | steamworks4j |

```
Tiny-Factory/
├── pom.xml          parent POM
├── core/            simulation: grid, items, belts, machines, recipes, economy  (pure Java + JUnit)
├── game/            jMonkeyEngine app: rendering, first-person controls, build mode, UI, audio
├── assets/          models, textures, sounds, data/*.json
└── docs/            this document
```

## 11. Scope

### MVP (2–3 weeks)
- First-person movement in the Garage Unit
- Supplier terminal: order materials and machines
- Crate deliveries, carry crates by hand
- Build mode with ghost preview, rotate, remove
- Machines: Input Hopper, Conveyor Belt, 3D Printer, Metal Press, Assembler, Shipping Dock
- Products: Phone Stand, Remote Control, Desk Fan
- Contracts, money, Rep 1–3
- Save and load
- Main menu, settings (mouse sensitivity, volume), Windows build

### After the MVP
- Tier 2–3 machines, Workshop and Production Plant buildings
- Power Drill and RC Car
- Steam integration, achievements, more sound and polish

## 12. Milestones

Based on about 15 sessions of 2–3 hours.

| # | Sessions | Goal | Done when |
|---|---|---|---|
| M0 | 1 | Setup | JDK 21, Maven, Git; an empty jME window opens with `mvn` |
| M1 | 2–3 | Walk around | Factory floor, walls, lighting, first-person controls, crosshair |
| M2 | 4–5 | Simulation core | Grid, items, belts and machines in `core`, with passing unit tests |
| M3 | 6–8 | Build mode | Place, rotate and remove machines; items visibly move on belts and get processed |
| M4 | 9–11 | Economy | Terminal UI, ordering, deliveries, crates, contracts, money, reputation |
| M5 | 12–13 | Persistence and content | Save/load, all MVP recipes, balance pass |
| M6 | 14–15 | Ship it | Menus, sounds, Windows `.exe`, README with screenshots/GIF for the resume |

## 13. Risks

| Risk | Mitigation |
|---|---|
| First-person 3D is the biggest scope risk | Grid placement instead of physics; cut tier 2 content first, never M0–M4 |
| Asset packs don't match each other | Pick one main pack; recolor with a shared palette |
| New to game dev | Simulation is plain Java (familiar territory); engine code is explained as it's written |
| Performance with many items | Simulation stores items per tile; render with shared meshes |

## 14. Open questions

- Final game name (check Steam for conflicts before making a store page)
- Whether to add a day/night cycle with rent or bills (adds pressure, adds scope)
