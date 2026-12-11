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

## Modules
- `core`: pure Java simulation (grid, belts, machines, recipes, economy), unit tested with JUnit 5
- `game`: jMonkeyEngine app (rendering, first-person controls, build mode, UI)
