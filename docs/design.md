# Design

A mobile camera app that visualizes what vision-deficient people see (color blind, myopia, presbyopia etc.), and then performs automatic real-time adjustments within the camera view to help people see better.

The app offers several camera-view modes, independent of the type of vision deficiency:
* **Normal:** Standard camera view. This is the default mode.
* **Simulation:** Shows people with typical vision how someone with a particular vision deficiency may see the world.
* **Correction:** Helps people with vision deficiencies see more clearly through the camera view, with adjustable settings such as contrast, brightness, and color saturation.
* **Comparison:** Combines simulation and correction in a swipeable, side-by-side view, allowing users to compare the simulated and corrected views for a particular deficiency.

In addition to the camera view, the app also offers photo and video capture, and the output should be in the corresponding mode above.

Per hackathon requirement, the skin of the app must be in pink color, which will change along with the camera content for the different modes above.

Structure the code so that the same backend core logic can be applied for different frontend surfaces and platforms, such as Android and iOS. (We will start with Android.)

See this [ideation document](./ideation.md) for more discussions.
