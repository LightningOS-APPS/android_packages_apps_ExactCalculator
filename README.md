# ExactCalculator

## LightningOS: Material 3 Expressive

![Calculator screenshots](screenshots/calculator_screenshots.jpg)

This fork of the LineageOS calculator has a calmer, Material 3 Expressive keypad and new tools.

**Look**
- Number keys are rounded squares, operators are round, AC is a soft red and = is an accent-coloured key with one sharp corner
- The result shows in your wallpaper's accent colour
- In portrait, only √ π ^ ! are shown; tap the Σ button in the top bar to show sin, cos, tan, ln, log, e, INV and DEG (remembered)
- Tap the RAD/DEG pill in the top bar to switch; History has its own button

**Converter** (⋮ → Converter)
- Currency: euro reference rates from the European Central Bank, via Frankfurter (free, no account). Rates are saved, so it still works offline with the last rates
- Units: length, weight, temperature, volume, area, speed, time and data
- Swap button, and the From amount can be typed directly

**Programmer** (⋮ → Programmer)
- 64-bit whole numbers in HEX, DEC, OCT and BIN at once; tap a base to type in it
- AND, OR, XOR, NOT, << and >>, plus + − × ÷ % and brackets

**Picture-in-picture** (⋮ → Picture-in-picture)
- Keeps the current sum and result on screen in a small window while you use another app. Android doesn't let PiP windows take taps, so it's for reading the result; tap it and choose expand to go back

**Home screen widget**
- A calculator card in your wallpaper colours with a full keypad (+ − × ÷ %) that works right on the home screen; ↗ or the display opens the app
- Resizable; default 3 × 4

**History notes**
- Every past calculation has an Add note pill: tap it to label what the sum was for. Notes are cleared with the history

**What's new**
- ⋮ → What's new lists the changes, and it opens by itself once after each update
- To add a release, add a string array to `res/values/changelog.xml`, list it at the top of `RELEASES` in `ChangelogActivity.java`, and raise `versionCode`

**Easter egg**
- Draw a lightning bolt (a zig-zag going down, like ⚡) across the keypad. A storm rolls in with clouds and rain, a branching bolt steps down from the clouds and strikes the key nearest your finger, the sky flashes twice and the keys jolt out in a shockwave. The struck key is scorched and catches fire, until the rain puts it out in a cloud of smoke. With sound: rain, a thunder crack and rumble, crackling fire and a hiss as it goes out (media volume). Long-pressing the RAD/DEG pill starts the storm too
- The sound (`res/raw/storm.ogg`) is synthesised, not recorded

**Building**
- In the ROM tree: `m ExactCalculator`
- For quick testing: `./gradlew assembleDebug`. This builds a separate `com.android.calculator2.dev` app

**Notes**
- The INTERNET permission is used only by the currency converter, to download exchange rates
