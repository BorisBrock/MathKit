# MathKit

An offline-first Android "super calculator" for school and university that feels as simple as a basic calculator.

**One smart input, many lenses.** Type any math and MathKit recognises what it is: a fraction sum, an equation, a whole number. The answer comes with up to three fitting next steps, such as *Show steps*, *Solve with steps*, *Check* or *Prime factors*. Everything else will live one tap away in the Tools tab, never on the main screen.

## Status

Early MVP (phase 1 of the plan). Working today:

- Smart input with live preview and a result card with lens chips
- Exact arithmetic with fractions and arbitrary precision (`0.1 + 0.2` is exactly `0.3`, `1/3 + 1/3 + 1/3` is `1`)
- Fraction arithmetic with step-by-step explanations
- Linear equations in `x`, solved with steps and a check
- Equations with roots, absolute values, logarithms and powers of `x` (`sqrt(x) = 5`, `abs(2x − 1) = 3`, `2^x = 8`, `ln(x) = 2`): the part with `x` is isolated, the function undone, and every solution checked so false ones from squaring are removed. Other equations, such as `2^x = 4 − x`, are solved numerically
- Systems of linear equations in x, y and z (`x + y = 5; x − y = 1`), solved by elimination with steps, a check, and a graph of the lines
- Whole-number lenses: prime factors, binary/octal/hex, divisors
- 2D graphs: a Graph lens on any expression in `x` (and "Graph both sides" on equations), pan and pinch-zoom, up to six functions in colour-blind-safe colours, asymptotes and undefined regions drawn correctly
- Keypad with three pages you swipe between: Basic, Scientific, and Letters (x, y, z, ; and variable letters)
- Scientific functions (degrees and radians), powers, roots, factorial, percent, `ans`
- Notebook: every calculation kept on the device and grouped by day; Store any result in a letter (a, b, c, …) and use it in any input, including graphs
- Four tabs: Calculate, Graph, Tools, Notebook; Tools is a placeholder for now
- Dark mode, no network permission

Next up: a 2D math renderer, then phase 2 (Tools hub with search, more algebra, calculus, geometry, unit converter).

## Project layout

| Module | What it holds |
| --- | --- |
| `core-math` | Pure Kotlin math engine: parser, exact rationals, evaluator, step generators, smart input analysis. No Android dependencies, tested with plain JVM tests. |
| `app` | The Android app: Jetpack Compose UI with Material 3. |

## Building

Requirements: JDK 17 or newer and the Android SDK (Android Studio sets this up).

```sh
./gradlew :core-math:test      # math engine tests, no Android SDK needed
./gradlew :app:assembleDebug   # debug APK in app/build/outputs/apk/debug/
```

Every push and pull request is built by GitHub Actions, which also uploads the debug APK as an artifact.

## Licence

MathKit is free software, licensed under the [GNU General Public License v3.0](LICENSE). The GPL keeps the door open for a GPL-licensed symbolic math engine (such as Symja) in later phases.
