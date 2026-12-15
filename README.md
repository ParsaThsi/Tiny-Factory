# Tiny Factory

A first-person factory builder written in Java with jMonkeyEngine. See [docs/DESIGN.md](docs/DESIGN.md).

## Requirements
- JDK 21 (`JAVA_HOME` must point to it)
- Nothing else: the Maven Wrapper (`mvnw`) downloads Maven automatically

## Commands (from the project folder)

| What | Command |
|---|---|
| Build + run tests | `.\mvnw.cmd package` |
| Run tests only | `.\mvnw.cmd test` |
| Run the game | `.\mvnw.cmd compile exec:java -pl game -am` |
| Run the built JAR | `java -jar game\target\tiny-factory.jar` |

In IntelliJ: open the folder, set Project SDK to JDK 21, then run `TinyFactoryApp`.

## Controls
| Key | Action |
|---|---|
| WASD / mouse | Walk / look |
| Shift | Sprint |
| E | Interact: use the order computer, pick up a box, restock a machine or workstation tray, step up to the workbench, take products from an output crate, ship a box, throw a box in the bin |
| Q | Put down the box you're carrying |
| E on a machine (empty hands) | Machine menu: choose its product, take loaded parts back out, take products |
| At the bench | Left mouse: drag parts, click the screen to switch product, click the crate to take products. Right-click: take a tray's parts back out, or take a half-built product apart |
| E on a storage locker | Holding a box: store it. Empty hands: open it and take a box out |
| E on a packed crate | Set up the equipment inside (for now: a storage locker by the right wall) |
| Esc | Close a menu or step back from the bench; press twice to quit |

## Screenshot mode
Saves one image and exits, with player input off:
`java -Dtf.screenshot=screenshots -Dtf.screenshotAt=17 -Dtf.demo=boxes -Dtf.pitch=38 -jar game\target\tiny-factory.jar`
(`tf.demo` is `boxes` to order three boxes at start, `computer` to open the shop with a few parts in the cart, `contracts` / `work` to show accepted contracts (computer open / closed), `summary` for the end-of-day screen, `machine` for the machine menu, `locker` / `lockermenu` for a set-up locker, or `assembly` to stock the workstation and assembler and keep the bench working. `tf.x`/`tf.z` move the camera, `tf.yaw`/`tf.pitch` aim it.)

## How to play (so far)
Each day runs from 08:00 to 18:00 (10 real minutes). Fill contracts to earn money and XP; rent goes up every few days, and ending two days in a row in debt closes the factory.
1. Use the computer on the left wall. On the Contracts tab, accept the jobs you can finish today. On the Shop tab, click + / - to fill your cart, then Checkout. Boxes arrive at the loading door after 15 s.
2. Carry a box to the workstation at the back and press E to fill its tray. With empty hands, press E on the bench to step up to it: drag the main part onto the mat, each attachment onto its outline, then the finished product into the crate. E/Esc steps back.
3. Back on the floor, take the products out of the crate with E and carry the box to the shipping pallet in the front-right corner. Press E to ship and get paid.
4. At level 2 you get an Assembler T1, which assembles by itself once its parts are stocked; empty its crate before it fills up.
5. At 18:00 (or when you clock out at the time clock by the door: press E twice) you see the day's summary, then the next morning starts.

## Modules
- `core`: pure Java simulation, unit tested with JUnit 5
  - `data`: items, machines and recipes loaded from JSON (`core/src/main/resources/data`)
  - `sim`: grid, conveyor belts, processing machines, hoppers, docks; fixed 20 ticks/second
  - `assembly`: the workstation (step-by-step hand assembly)
  - `logistics`: boxes, wallet, the supplier that delivers orders after a delay, and shipping payouts
  - `GameSession`: ties the factory, workstations, money, supplier and shipping together for one playthrough
- `game`: jMonkeyEngine app (rendering, first-person controls, UI)
  - `interact`: raycast "look at it and press E" system, carried and stacked boxes, workstation and crates
  - `ui`: the order computer screen

## How the simulation works
- Everything runs on integer ticks (20 per second), so results are exact and repeatable.
- A belt holds 2 items, moves them one tile per second and hands them to the building in front.
- Processing machines (3D printer, press, assembler) share one class; what they do comes from recipe data.
- The game reads the simulation each frame and blends between ticks so items glide smoothly.
