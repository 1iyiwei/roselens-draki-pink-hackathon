# Algorithms

How RoséLens simulates and corrects vision deficiencies, where each step lives in
the code, how it is validated, and where it falls short. Read the
[limitations](#limitations) before relying on any of this for more than a demo.

## Where things live

| Stage | Reference implementation (Kotlin, tested) | GPU version |
| --- | --- | --- |
| sRGB ↔ linear light, simulation, correction, adjustments | `core/…/VisionMath.kt` | `app/…/render/VisionShader.kt` |
| Simulation matrices | `core/…/MachadoMatrices.kt`, `VisionDeficiency.kt` | uniform `simMatrix` |
| Correction matrices | `VisionMath.correctionMatrix` | uniform `corrMatrix` |
| Focus blur sizes, depth estimate, sharpen | `core/…/FocusDeficiency.kt` (`FocusMath`) | `blurAt`, `farness`, `correct` |
| Colour difference (validation only) | `core/…/ColorMetrics.kt` | — |

The matrices are computed in `core` and passed to the shader as uniforms, so the
shader holds no vision constants. The focus constants that the shader needs (`NEAR_UNTIL`,
`FAR_FROM`) are interpolated into the shader source from `FocusMath`. The shader
mirrors the Kotlin steps. The Kotlin unit tests cover the maths; an on-device test
(`app/src/androidTest/…/ShaderRenderingTest.kt`) runs the real shader and checks it
against the Kotlin reference (see [Does the GPU match?](#does-the-gpu-match)).

## Colour vision

### 1. Linear light

All colour maths happens in linear RGB. Pixels are decoded with the sRGB transfer
function, transformed, then re-encoded and clamped to the gamut:

```
c_lin = c / 12.92                       if c <= 0.04045
      = ((c + 0.055) / 1.055) ^ 2.4     otherwise
```

(the inverse is used on the way out). Doing the matrix step on gamma-encoded values
would give visibly wrong hues.

### 2. Simulation: what the affected viewer sees

**Protan, deutan, tritan.** Machado, Oliveira & Fernandes (2009) model colour vision
deficiency by changing the spectral sensitivity of the affected cone type and
expressing the result as one 3×3 matrix per severity in linear RGB. Severity 0.0 is
normal vision (identity). Severity 1.0 is the complete form: protanopia,
deuteranopia, tritanopia. Values in between are the partial, "anomalous" forms:
protanomaly, deuteranomaly, tritanomaly.

The app uses the published tables verbatim: 11 matrices per type at severities
0.0, 0.1 … 1.0 (`MachadoMatrices.kt`, source in the file header). A severity between
two steps is a linear blend of its two neighbours. This is an approximation: the
published matrices change smoothly with severity, but the blend is this project's
choice, not something taken from the paper:

```
S(s) = (1 - t) * M[floor(10 s)] + t * M[ceil(10 s)],   t = 10 s - floor(10 s)
simulated = encode( clamp( S(s) * decode(pixel) ) )
```

Two properties are tested: every row sums to 1 (so grays stay gray), and the amount of
simulated change never decreases as severity rises.

**Monochromacy (achromatopsia).** No cone signal survives, so the viewer sees only
luminance. Every output channel is the Rec. 709 relative luminance
`Y = 0.2126 R + 0.7152 G + 0.0722 B` of the linear colour. There is no severity
control for this type. Real monochromacy usually also brings light sensitivity and
reduced sharpness, which is not simulated.

### 3. Correction: helping the affected viewer

The correction is **daltonization by error redistribution**, in the tradition of
Fidaner, Lin & Ozguven (2005); the constants below are the ones commonly circulated
for the method, so check the original report before citing them as its own. It is computed from what the viewer actually loses,
not from a fixed filter:

1. Simulate the colour for this viewer: `S x`.
2. The **error** is what the viewer cannot perceive: `e = x - S x`.
3. Move that error into channels the viewer can still use, using an
   **error-shift matrix** `D`, and add it back to the original:

```
corrected = x + strength * D * (x - S(s) x)
          = (I + strength * D * (I - S(s))) x
```

The second line is one matrix per frame, which is why the shader needs a single
multiply per pixel. `s` is the severity, so the correction scales with how much the
viewer loses: severity 0 gives the identity and a stronger deficiency shifts more.
`strength` is the user's "Correction strength" slider (0 to 2; 1 is the plain
algorithm).

The error-shift matrices (`VisionDeficiency.kt`, `ErrorShift`):

| Type | `D` rows (R, G, B output) | Idea |
| --- | --- | --- |
| Protan, deutan | `[0 0 0]`, `[0.7 1 0]`, `[0.7 0 1]` | Red–green signal is lost. Keep the G and B errors in place; move 70% of the red error into G and B. This is the widely used daltonization matrix, attributed to Fidaner et al. |
| Tritan | `[1 0 0.7]`, `[0 1 0.7]`, `[0 0 0]` | Blue–yellow signal is lost. The same construction mirrored onto blue: move 70% of the blue error into R and G. **Not a published constant**; it follows the protan/deutan construction. |
| Monochromacy | every row `[0.5 -0.5 0.3]` | No chroma survives, so turn colour difference into **lightness** difference: the lightness shift is `0.5 r' - 0.5 g' + 0.3 b'` (offsets from gray), so reds get lighter and greens darker. **Heuristic constants**, chosen so that every sampled confusion pair clears a just-noticeable difference. |

After daltonization the user's contrast, brightness and saturation are applied in
sRGB: saturation about the Rec. 709 luma, then contrast about mid-gray, then
brightness, then clamp.

### 4. Does the correction actually help?

The unit tests check this directly instead of trusting the construction.

For protanopia and deuteranopia the published severity-1.0 matrices are rank 2 (their
determinants are about 1e-7), so there are exact **confusion pairs**: two different
colours `a` and `a + t v`, where `S v = 0`, that the simulated viewer sees as the same
colour. The test takes eight base colours, builds the largest in-gamut confusion pair
for each, and measures the CIE76 colour difference **as the simulated viewer sees
it**, before and after correction. The threshold is one just-noticeable difference,
ΔE ≈ 2.3 (`ColorMetrics.JUST_NOTICEABLE_DELTA_E`).

Measured with a numerical prototype of the same maths (the unit tests assert the
thresholds, not these exact numbers):

| Type | Visible difference of a confusion pair, before → after correction |
| --- | --- |
| Protan | 0.0 → 5.4 to 18.8 |
| Deutan | 0.0 → 5.9 to 25.1 |
| Monochromacy (equal luminance, different hue) | 0.0 → 2.9 to 13.3 |
| Tritan | 5.5 to 10.1 → 8.8 to 16.4 (not exact confusions, see below) |

Machado's tritanopia matrix is **not** rank 2 (determinant about 0.24), so tritan
"confusion pairs" are not truly invisible even before correction. The test therefore
only requires that correction increases the difference for every pair. The gain is
real but modest, and in one sampled case close to nothing. Tritan correction is the
weakest of the four.

A second check removes the correction on purpose (zeroing the error shift) and
confirms those tests fail, so they are able to detect a broken correction.

**What this does and does not prove.** The simulation matrices are the model of the
viewer, and the correction is built from the same model. The tests show the correction
does what it is designed to do under that model. They are not evidence about real
people. See the limitations.

### Does the GPU match?

`ShaderRenderingTest` is an instrumented test that runs on a device and feeds synthetic
frames through the same offscreen path photos use (`PhotoWriter.renderToBitmap`):

- **Colour:** twelve swatches (saturated, pastel, dark, light, the sponsor pink) are
  simulated and corrected for every deficiency type, at full and partial severity and
  with non-default contrast, brightness, saturation and strength. Every output channel
  must be within 3/255 of the Kotlin reference. Normal mode must leave colours alone.
- **Focus:** a fine black and white checkerboard is rendered per condition and the
  local sharpness of its top band (far) and bottom band (near) is measured.
  Hyperopia must be much blurrier at the bottom than at the top; presbyopia must blur
  only the bottom; myopia only the top; severity 0 must not blur; and the unsharp
  correction must make a softened frame sharper.
- **Combined:** with a colour and a focus condition both on, a solid swatch must match
  the colour condition alone (blur and sharpening leave flat colour unchanged), the
  checkerboard must keep the focus condition's near/far profile, and a fine red/blue
  pattern must match blur-then-recolour, not recolour-then-blur.

Run it with the phone attached:

```
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.roselens.app.ShaderRenderingTest \
  com.dragoniac.roselens.test/androidx.test.runner.AndroidJUnitRunner
```

(`am instrument` is used rather than `connectedAndroidTest` because Gradle uninstalls the
app afterwards.) Reinstall the app APK first whenever the app code changed, because
building the test APK does not rebuild the app.

## Interface colours follow the view

In Simulate, Correct and Compare, the controls layer gets the same shader as the camera
(`RoseLensApp.kt`), so the sponsor pink `#FFBAFF` and every other interface colour
shows as the simulated viewer would see it (deuteranopia turns it blue-lavender,
monochromacy turns it gray). In Compare, the divider splits the interface too. The
shader un-premultiplies the translucent layer, transforms the colour, and
re-premultiplies, so transparency is preserved. Focus conditions are not applied to
the interface layer, because blurring the controls would make the app unusable; when
a colour condition is combined with a focus condition, the interface still gets the
colour change.

## Combining colour and focus

A colour condition and a focus condition are independent: the panel allows one from
each group, either, or neither (tapping a selected chip clears it). The shader applies
them in the order light meets the eye:

```
simulate(x) = colour( blur(x) )                 # optics first, then the retina
correct(x)  = adjust( colourCorrect( sharpen(x) ) )
```

The order matters at fine detail: blurring red and blue cells to purple and then
simulating gives a different result from simulating each cell and then blurring. Flat
areas are unaffected by blur, so there the result equals the colour condition alone.
Captured files name both conditions, e.g. `..._simulation_deuteranopia_hyperopia.jpg`.

## Focus (myopia, hyperopia, presbyopia)

These are optical conditions, so they are simulated as blur and "corrected" as
sharpening.

### Simulation

A **disk blur** is used, since defocus blur is a disk (a circle of confusion), not a
gaussian. It takes 48 samples on a golden-angle spiral inside the radius, rotated per
pixel by a hash of the pixel position so the sparse sampling shows as fine grain
instead of a visible lattice.

The radius is a fraction of the view width, so the look is the same at any resolution:

```
radius(depth) = width * maxBlurFraction * severity * mix(nearWeight, farWeight, farness)
```

### Near and far without a depth sensor

A phone camera frame has no depth. The app uses a **ground-plane prior**: the bottom of
the frame is assumed near and the top far.

```
farness(y) = smoothstep(0.25, 0.85, 1 - y / height)    (y from the top)
```

Near until 25% up from the bottom, far from 85% up, smooth in between
(`FocusMath.farness`, mirrored in the shader).

| Condition | Near weight | Far weight | Max blur (fraction of width) | Behaviour |
| --- | --- | --- | --- | --- |
| Myopia | 0.0 | 1.0 | 0.030 | Close things sharp, distance blurry. |
| Hyperopia | 1.0 | 0.25 | 0.022 | Close things blurry; distance mostly clear, slightly soft. |
| Presbyopia | 1.0 | 0.0 | 0.015 | Close things blurry; distance sharp. |

Hyperopia and presbyopia look alike here because both blur the near field; they differ
only in how much softness remains at distance. In reality presbyopia is an age-related
loss of near focusing and hyperopia is a refractive error that young eyes can partly
compensate for.

### Correction

An **unsharp mask**: `corrected = x + 0.8 * (x - blur(x))` with a blur radius of 0.3% of
the view width, followed by the user's contrast, brightness and saturation. This raises
edge contrast so detail is easier to pick out. It does **not** undo optical blur
(that would need the viewer's actual blur kernel and deconvolution, and it amplifies
noise).

## Naming colours (tap to ask)

Tapping bare camera image names the colour there, in two steps:

1. **Offline, instant.** The next camera frame (before any vision filter) is read at the
   tap: `ViewMapping.fillCenter` maps the view point to the frame (the preview and the
   analysis stream are both 16:9, so the mapping is a centred fill), and
   `ColorNames.averagePatch` averages a patch about 1.2% of the short edge across, in
   linear light. `ColorNames.nearest` picks the closest of about 50 everyday colour names
   in CIE L\*a\*b\*, each tagged with its basic colour family ("Salmon (pink)").
2. **Vision model, a moment later.** A square crop (60% of the short edge, 512 px) with
   the tapped spot inside a black-and-white ring goes to an OpenAI-compatible chat
   endpoint (`VisionAsk`), with the measured hex value as a hint. The model answers in
   JSON with a colour name corrected for lighting, its family, the object, and one
   sentence. Its name then leads the card and the camera reading becomes a footnote,
   because exposure and white balance often make the raw pixel darker or warmer.

The crop is always the unfiltered frame, so the answer describes the real colour
whatever view (Simulate, Correct, Compare) is on screen.

**Object mode.** The Color / Object switch under the RoséLens badge changes what a tap
asks. In Object mode the request uses a prompt aimed at low or blurry vision: name the
object as specifically as possible and give one useful detail, such as short text that
can be read on it (and never guess text that cannot be read). There is no offline
answer, so the card waits for the model. The crop is sent at native resolution (about
650 px from a 1080p frame) with `detail: high` so small print survives; this makes
object asks slower than colour asks (about 3–4 s against about 2 s on a phone on Wi-Fi).
Picking a focus condition alone switches taps to Object; picking a colour condition
alone switches them back to Color.

**Voice.** Answers are read aloud with the phone's built-in text-to-speech (offline, no
API). The Voice / Mute switch turns it off; a new tap or dismissing the card stops
speech in progress.

Setup: add to `local.properties` (not committed)

```
ai.apiKey=...
ai.baseUrl=https://api.openai.com/v1   # or another OpenAI-compatible endpoint, e.g. a router
ai.model=gpt-4.1-mini
```

Without `ai.apiKey` the build falls back to the `OPENAI_API_KEY` environment variable;
with neither, only the offline name is shown. The same happens while the phone has no
working internet connection (`rememberOnline`, from Android's connectivity callbacks):
the Color / Object switch is hidden, taps name colours offline, and Voice speaks that
name. The key is compiled into the debug APK, so
do not share debug builds made with a real key. Release builds always have an empty key
and no internet permission, so they name colours offline only. Debug builds save the last image sent to the
model as `cache/last_ask.jpg` (`adb exec-out run-as com.dragoniac.roselens cat cache/last_ask.jpg`).

## Capture

Photos and video are not screenshots. `CaptureController` receives RGBA camera frames
from CameraX `ImageAnalysis`; `OffscreenRenderer` draws each wanted frame through the
**same shader** with `HardwareRenderer` into an `ImageReader` surface (photos, saved as
JPEG) or the `MediaRecorder` input surface (video, H.264, no audio). Saved media
therefore matches the selected mode, and a mode change during recording is recorded.
Output is the full camera frame, upright for the current rotation, not the cropped
on-screen view. The interface colour layer is not part of the saved media.

## Limitations

- **No human validation.** Nothing here has been checked against people with colour
  vision deficiency or against clinical tests (for example Ishihara plates). The tests
  only show internal consistency under the Machado model.
- **Population model, not a person.** Matrices describe a typical viewer at a given
  severity. Real deficiencies vary, and the severity slider is not a diagnosis.
- **Display dependent.** The matrices assume an sRGB display. Wide-gamut screens, night
  modes and brightness change what the viewer actually sees.
- **Correction recolours the world.** It cannot restore information the viewer lost; it
  re-encodes it into channels they can use, so colours look wrong to anyone with normal
  vision. That is why Compare exists. Strong corrections also clip at the gamut edge.
- **Tritan and monochromacy corrections are weaker or heuristic.** The tritan shift
  matrix and the monochromacy constants are not published values.
- **Near and far is a guess.** The depth estimate fails when the camera looks at a flat
  wall or points straight down at a page. Replacing it with a depth model is the obvious
  upgrade (a monocular depth network, or a time-of-flight sensor where present).
- **Focus conditions are simplified.** Real refractive error also changes with pupil
  size, astigmatism adds directional blur, and none of that is modelled. The sharpening
  "correction" is a legibility aid, not a substitute for lenses.
- **Only synthetic scenes are tested on the GPU.** Swatches and a checkerboard, not
  real camera footage, and on one phone.

## References

- G. M. Machado, M. M. Oliveira, L. A. F. Fernandes. "A Physiologically-based Model for
  Simulation of Color Vision Deficiency." IEEE Transactions on Visualization and
  Computer Graphics 15(6), 2009. Matrices as tabulated in G. M. Machado, *A model for
  simulation of color vision deficiency and a color contrast enhancement technique for
  dichromats*, 2010. <http://www.lume.ufrgs.br/handle/10183/26950>
- H. Brettel, F. Viénot, J. D. Mollon. "Computerized simulation of color appearance for
  dichromats." Journal of the Optical Society of America A 14(10), 1997.
- F. Viénot, H. Brettel, J. D. Mollon. "Digital video colourmaps for checking the
  legibility of displays by dichromats." Color Research & Application 24(4), 1999.
- M. Fidaner, P. Lin, O. Ozguven. "Analysis of Color Blindness." Stanford EE368 project
  report, 2005 (the daltonization error-shift matrix).
