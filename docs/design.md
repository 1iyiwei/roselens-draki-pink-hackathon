# Design

A mobile camera app that visualizes what vision-deficient people see (color blind, myopia, presbyopia etc.), and then performs automatic real-time adjustments within the camera view to help people see better.

The app offers several camera-view modes, independent of the type of vision deficiency:
* **Normal:** Standard camera view. This is the default mode.
* **Simulation:** Shows people with typical vision how someone with a particular vision deficiency may see the world.
* **Correction:** Helps people with vision deficiencies see more clearly through the camera view, with adjustable settings such as contrast, brightness, and color saturation.
* **Comparison:** Combines simulation and correction in a swipeable, side-by-side view, allowing users to compare the simulated and corrected views for a particular deficiency.

In addition to the live camera view, the app will support taking photos and recording videos. Captured media will reflect the currently selected mode.

To meet the hackathon requirement, the app's interface will use a pink visual theme that adapts alongside the camera content for each mode. Pink color: FFBAFF.

Structure the code around shared backend core logic that can support multiple frontend surfaces and platforms, such as Android and iOS. Development will begin with Android.

See this [ideation document](./ideation.md) for more discussions.
