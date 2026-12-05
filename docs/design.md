# Design

A mobile camera app that visualizes what vision-deficient people see (color blind, myopia, presbyopia etc.), and then performs automatic real-time adjustments within the camera view to help people see better.

The app offers several camera-view modes, independent of the type of vision deficiency:
* **Normal:** Standard camera view. This is the default mode.
* **Simulation:** Shows people with typical vision how someone with a particular vision deficiency may see the world.
* **Correction:** Helps people with vision deficiencies see more clearly through the camera view, with adjustable settings such as contrast, brightness, and color saturation.
* **Comparison:** Combines simulation and correction in a swipeable, side-by-side view, allowing users to compare the simulated and corrected views for a particular deficiency.

In addition to the live camera view, the app will support photo capture and video recording. Captured media will reflect the currently selected mode.

AI will provide additional assistance, such as identifying the color or object of a selected area within the camera view.

To meet the hackathon requirement, the interface will use a pink visual theme that adapts to the camera content in each mode. The designated pink color is `#FFBAFF`.

The codebase will use shared backend core logic to support multiple frontend surfaces and platforms, including Android and iOS. Development will begin with Android.

See this [ideation document](./ideation.md) for more discussions.
