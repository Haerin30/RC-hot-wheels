# RC Hot Wheels (NeoForge 1.21.1)

Drive miniature RC Hot Wheels cars around your Minecraft 1.21.1 world with arcade drifting, turbo boost, a handheld remote controller, and a toggleable RC chase camera.

## Features

- **6 Collectible RC Hot Wheels Castings**:
  - **RC Flame Runner** *(Common)* — Classic flame-red muscle coupe with supercharger scoop.
  - **RC McLaren P1** *(Rare)* — Papaya orange hypercar with teardrop canopy and active rear wing.
  - **RC Porsche 911 GT3** *(Rare)* — Electric cobalt fastback with tall swan-neck racing wing.
  - **RC Lamborghini Aventador** *(Epic)* — Acid-lime razor wedge with wide intakes and GT wing.
  - **RC Formula 1 Racer** *(Epic)* — Open-wheel F1 fuselage with front aero wing, cockpit halo, and tall rear wing.
  - **RC Bugatti Chiron** *(Legendary)* — Two-tone royal blue & carbon hypercar with ultimate turbo speed and blue flames.
- **Mint-in-Box Carded Blister Packs**:
  - Cars traded from the **RC Hot Wheels Dealer** come **carded in real-life blister packs**!
  - **Display Mint-in-Box**: Right-click any wall to hang on a pegboard or right-click a shelf/table to stand on a mini easel—renders the collector card, a 3D miniature casting inside, and a translucent glossy plastic blister bubble.
  - **Unbox & Drive**: Hold Right-click in the air (or Sneak + Hold Right-click) to rip open the blister pack with a tearing/peeling animation, flying cardboard crumbs, and an elastic collector reveal!
- **Live Villager Grand Prix Stadium Builder (`Grand Prix Arena Blueprint`)**:
  - Buy a **Grand Prix Arena Blueprint** from the **RC Hot Wheels Dealer** (or craft one) and right-click open ground to place a construction stake.
  - A nearby villager (or newly arrived RC Dealer builder) actively walks around the site constructing a full **27×27 Grand Prix Stadium** block-by-block in real time—complete with a 3-lane Racing Asphalt circuit, Hot Wheels Orange Track & Turbo Boosters, infield Stunt Jump Ramps, checkered Start/Finish gantry arch, 4 corner floodlights, spectator bleachers, and a Pit Lane showroom with a built-in RC Stall & Glass Display Cases!
- **Hot Wheels Race Track & Asphalt Road System**:
  - **Hot Wheels Orange Track**: Low-profile orange track with raised side guide rails that gives RC cars a **+16% speed boost**.
  - **Hot Wheels Turbo Booster**: Glowing motorized boost pad that launches RC cars forward, refills +30 boost energy, and triggers a free speed surge.
  - **Hot Wheels Stunt Ramp**: Angled directional launch ramp that sends fast RC cars soaring into the air for gap jumps and stunts.
  - **Racing Asphalt Road**: Dark tarmac with dashed center lines and F1 red-and-white curbs giving **+12% speed** and **+20% faster drift turbo charging**.
- **RC Glass Display Case / Collector Shelf**:
  - Craft (or buy from the dealer) stackable, softly LED-lit **RC Glass Display Cases** to build a Hot Wheels showroom wall!
  - Right-click the lower or upper half of the case with up to **2 loose 3D RC cars** to angle them on the 2-tier glass shelves, or place **1 Mint-in-Box Carded Pack** inside (the middle glass shelf automatically hides to form a full-height collector vitrine).
  - Right-click with an empty hand to take cars back out.
- **RC Hot Wheels Stall & Villager Dealer**:
  - Craft and place an **RC Hot Wheels Stall** near an unemployed villager to assign them the **RC Hot Wheels Dealer** profession (dealers stay close to their stall so they are always easy to find!).
  - Trade **Emeralds** across 5 tiers (Novice → Master) for Carded RC packs (Flame Runner, McLaren, Porsche, Lamborghini, Formula 1, and Bugatti), remote controllers, track/drift supplies, and extra stalls.
- **Arcade Driving, Drifting & Turbo Boost**:
  - Smooth acceleration, braking, reverse, slab/stair climbing, and jump pitch.
  - Hold `Space` while turning at speed to drift, build boost energy, and charge a **Mini-Turbo** burst (orange → blue sparks).
  - Hold `Shift` or `Ctrl` to fire the turbo boost with dual exhaust flame particles.
- **Handheld RC Remote Controller**:
  - Right-click any RC car to pair (placing a car also auto-pairs with an unpaired controller in your inventory).
  - Hold the paired controller to drive while your player stands still; switch hotbar slots to walk normally again.
- **Toggleable RC Follow Camera, Long-Range Rendering & Racing HUD**:
  - Press `V` or **Right-Click** in the air with the paired controller to toggle the smooth chase camera.
  - While in RC Follow-Camera, terrain chunks and entities dynamically stream around the RC car so you can drive smoothly across massive arenas (up to `2,048` blocks away from your character!).
  - In Player View, RC cars disable distance/frustum culling (up to 64-chunk tracking) and display a subtle distance marker chevron above your paired car when `> 28m` away.
  - Live HUD displays speed (`KM/H`), turbo boost gauge, drift charge meter, distance, and active camera mode.

## Controls (While Holding a Paired RC Controller)

| Input | Action |
|---|---|
| `W` / `S` | Accelerate / Brake & Reverse |
| `A` / `D` | Steer Left / Right |
| `Space` | Drift (hold while turning to slide & charge Mini-Turbo) |
| `Shift` or `Ctrl` | Turbo Boost |
| `V` or `Right-Click` | Toggle RC Follow Camera |
| `R` | Recall RC Car back to your feet |
| `Sneak + Right-Click` / Punch car | Pick up the RC car |

## Building from Source

Requires **Java 21** (automatically provisioned via Gradle toolchains if needed).

```bash
./gradlew build
```

The compiled mod JAR will be output to `build/libs/rchotwheels-1.6.1.jar`.

To test directly in a dev client:

```bash
./gradlew runClient
```
