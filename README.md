# RC Hot Wheels (NeoForge 1.21.1)

Drive miniature RC Hot Wheels cars around your Minecraft 1.21.1 world with arcade drifting, turbo boost, a handheld remote controller, and a toggleable RC chase camera.

## Features

- **RC Hot Wheels Car Entity**: Custom low-poly 3D model with spinning tires, steering front wheels, rear racing spoiler, dual chrome exhausts, and a flexible whip RC antenna that sways with acceleration and drifting.
- **Arcade Driving, Drifting & Turbo Boost**:
  - Smooth acceleration, braking, reverse, slab/stair climbing, and jump pitch.
  - Hold `Space` while turning at speed to drift, build boost energy, and charge a **Mini-Turbo** burst (orange → blue sparks).
  - Hold `Shift` or `Ctrl` to fire the turbo boost with dual exhaust flame particles.
- **Handheld RC Remote Controller**:
  - Right-click any RC car to pair (placing a car also auto-pairs with an unpaired controller in your inventory).
  - Hold the paired controller to drive while your player stands still; switch hotbar slots to walk normally again.
- **Toggleable RC Follow Camera & Racing HUD**:
  - Press `V` or **Right-Click** in the air with the paired controller to toggle the smooth chase camera.
  - Live HUD displays speed (`KM/H`), turbo boost gauge, drift charge meter, distance, and active camera mode.
- **RC Hot Wheels Stall & Villager Dealer**:
  - Craft and place an **RC Hot Wheels Stall** near an unemployed villager to assign them the **RC Hot Wheels Dealer** profession.
  - Trade **Emeralds** across 5 villager tiers (Novice → Master) for RC Hot Wheels cars, remote controllers, orange track concrete, packed ice drift tiles, slime stunt blocks, and spare stalls, or sell redstone/iron/copper/coal for emeralds.

## Controls (While Holding a Paired RC Controller)

| Input | Action |
|---|---|
| `W` / `S` | Accelerate / Brake & Reverse |
| `A` / `D` | Steer Left / Right |
| `Space` | Drift (hold while turning to slide & charge Mini-Turbo) |
| `Shift` or `Ctrl` | Turbo Boost |
| `V` or `Right-Click` | Toggle RC Follow Camera |
| `Sneak + Right-Click` / Punch car | Pick up the RC car |

## Building from Source

Requires **Java 21** (automatically provisioned via Gradle toolchains if needed).

```bash
./gradlew build
```

The compiled mod JAR will be output to `build/libs/rchotwheels-1.1.0.jar`.

To test directly in a dev client:

```bash
./gradlew runClient
```
