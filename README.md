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
| E | Interact: use the order computer, pick up a box, restock a machine, throw a box in the bin |
| Q | Put down the box you're carrying |
| Esc | Close the computer / quit |

## Screenshot mode
Saves one image and exits, with player input off:
`java -Dtf.screenshot=screenshots -Dtf.screenshotAt=17 -Dtf.demo=boxes -Dtf.pitch=38 -jar game\target\tiny-factory.jar`
(`tf.demo` is `boxes` to order three boxes at start, or `computer` to open the order screen.)

## Modules
- `core`: pure Java simulation, unit tested with JUnit 5
  - `data`: items, machines and recipes loaded from JSON (`core/src/main/resources/data`)
  - `sim`: grid, conveyor belts, processing machines, hoppers, docks; fixed 20 ticks/second
  - `logistics`: boxes, wallet, and the supplier that delivers orders after a delay
  - `GameSession`: ties the factory, money and supplier together for one playthrough
- `game`: jMonkeyEngine app (rendering, first-person controls, UI)
  - `interact`: raycast "look at it and press E" system, carried and stacked boxes
  - `ui`: the order computer screen

## How the simulation works
- Everything runs on integer ticks (20 per second), so results are exact and repeatable.
- A belt holds 2 items, moves them one tile per second and hands them to the building in front.
- Processing machines (3D printer, press, assembler) share one class; what they do comes from recipe data.
- The game reads the simulation each frame and blends between ticks so items glide smoothly.
