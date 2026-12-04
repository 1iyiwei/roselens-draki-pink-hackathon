# Ideation

A mobile app that visualizes what vision-deficient people see (color blind, myopia, presbyopia etc.), and then performs automatic real-time adjustments within the camera view to help people see better.

A mobile app that helps people better frame a photo using traditional photography guidelines (rule of thirds, etc) and AI to suggest improvements.

Discussions with [Google Gemini](https://share.google/aimode/XpOkS4H2FdUHANK9z) below:

The hackathon starts at 4 pm and ends at 11 pm according to the event page https://luma.com/8itaqp8x so I only have time to build a small app. Given my graphics/HCI background, I have 2 ideas and would like to brainstorm with you:

1. A mobile app that visualizes what vision-deficient people see (color blind, myopia, presbyopia etc.), and then performs automatic real-time adjustments within the camera view to help people see better.

2. A mobile app that helps people better frame a photo using traditional photography guidelines (rule of thirds, etc) and AI to suggest improvements.

* * *

I would choose Idea 1 (Real-Time Vision Simulation & Assistive Camera), especially given your graphics and HCI background and the tight 4:15-hour build window (4:30 PM kickoff to 8:45 PM submission).
Real-time GPU shader manipulation on a mobile camera feed hits the exact sweet spot for a visual, interactive demo that feels like magic in a 2-minute judge pitch, whereas AI photo-framing coaching runs into higher latency and UX friction during live demos.

Head-to-Head Comparison for Tomorrow's Sprint

| Factor | Idea 1: Vision Simulator & Assistive Camera | Idea 2: AI Photo Framing Coach |
| --- | --- | --- |
| **Build Complexity (4 hrs)** | **Low-to-Medium.** Relies on deterministic real-time shaders (GLSL/Metal/WebGL) and color matrices. Zero API latency in the core loop. | **Medium-to-High.** Requires real-time object/saliency detection plus VLM calls (OpenAI/Runware) for coaching, risking latency during live judging. |
| **The "Pink" Theme Fit** | **Natural & Thematic.** Deuteranopia/protanopia struggles directly with reds/pinks. Shifting unperceivable pinks/reds into high-contrast, distinguishable hues ties directly to the brand. | **Cosmetic.** The UI can be pink, but the core camera problem isn't inherently tied to color perception. |
| **Live Demo Impact** | **Instant.** Judges can hold your phone up to a colorful room or pink Draki swag, toggle "Simulate" vs. "Assist," and immediately see the difference at 60fps. | **Dependent on Scene.** Requires finding a poorly framed subject in a crowded hackathon venue and waiting for AI suggestions. |
| **Sponsor Alignment** | Can use **OpenAI** (Vision API) for an optional "Read & Enhance Menu/Label" voice mode alongside your custom shader pipeline. | Heavy reliance on **OpenAI** or **Runware** for compositional critique and generative reframing. |
| --- | --- | --- |

* * *

How to Scope Idea 1 for a Winning 4-Hour Build

To make this shine by 8:45 PM without getting bogged down in native camera permissions or app store wrappers, consider building a mobile-first PWA (React/Vite + WebGL/Three.js or raw fragment shaders) or using LingCode if you want a native wrapper:
1. The "Pink Contrast" Hook (Daltonization + Edge Enhancement):
	• Simulate Mode: Implement Brettel/Viénot color-blindness simulation matrices (Protanopia, Deuteranopia, Tritanopia) plus a simple radial Gaussian blur / chromatic aberration shader for myopia/cataracts.
	• Assist Mode: Apply real-time Daltonization (shifting lost red/pink-green information into luminance and blue-yellow channels) combined with local contrast / unsharp mask edge enhancement so text and pink UI elements pop clearly.
2. Tactile HCI Interaction (Split-Screen Wipe):
	• Give the app a sleek, fully pink glassmorphic UI with a draggable vertical split-screen slider right over the live camera feed: Simulated Vision on the left, Corrected/Enhanced Vision on the right. Judges love physically dragging a slider to compare rendering passes.
3. Lightweight AI Bonus (15-minute add-on):
	• Add a single pink "AI Read" button that snaps a frame and sends it to OpenAI to summarize small text or describe colors in the scene via TTS—giving you clean sponsor integration without slowing down your 60fps shader loop.

If You Prefer Idea 2 Instead

If you decide to go with the Photo Framing Coach, keep it fast by running lightweight client-side composition overlays (rule-of-thirds grid, horizon level via device gyroscope, golden spiral) in real time, and only trigger an OpenAI Vision critique when the user half-presses or taps a "Check Composition" button—returning a punchy, 5-word directional nudge (e.g., "Step left, tilt slightly up") with visual arrows on screen.
Which concept feels more exciting to build tomorrow, and would you like to:
Draft the GLSL fragment shader math (Daltonization + myopia blur) tonightOutline the mobile PWA / React camera boilerplate so you can start coding at 4:30 PMBrainstorm app names and a 60-second pitch hook tailored to the Draki judges

---

I would choose option 1; what would be a good project title (aside from "pink contrast")?

---

I would go with ChromaPink or RoséLens. Both feel like consumer lifestyle brands rather than sterile clinical utilities, which aligns well with the YC/EF/consumer judges at Draki.
Here are a few strong directions depending on the vibe you want to pitch:

1. Consumer & Design-Forward (Best for "Taste" & Brand Fit)

• ChromaPink: Clean, modern, and sounds like a real App Store utility. It immediately signals color perception (Chroma) paired with the hackathon theme.
• RoséLens: Plays on "rose-tinted glasses"—turning a common idiom about seeing the world differently into a literal assistive camera filter.
• TintShift: Short, punchy, and describes the exact Daltonization math happening in your fragment shader.

2. Optics & Graphics-Inspired (Subtle nod to your background)

• Fovea: Named after the part of the eye responsible for sharp central vision and color perception. Looks great in all-caps (FOVEA) on a minimalist pink splash screen.
• ClearPink: Simple, approachable, and highlights both visual clarity (fixing myopia/presbyopia blur) and the pink aesthetic.
• IrisPink: Connects the human eye directly to the hackathon's color identity.

3. Playful & Memorable

• PinkSight: Crisp, two-syllable, and easy for judges to remember when voting at 10:00 PM.
• SeePink: Works as both a command and a pun on how color-blind users actually perceive pink/red hues vs. how your app restores them.
If you want a killer one-liner for your submission form:
RoséLens — See the world through someone else's eyes, then bring it back into focus—all in pink.
Once you lock in a name, would you like to:
Generate the WebGL / GLSL fragment shader code for Daltonization and myopia/presbyopia simulation so you have a working graphics pipeline ready for tomorrowSketch out the mobile UI layout and pink color palette (HEX codes + split-screen slider UX)
