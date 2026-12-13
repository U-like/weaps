# MobFGSR Mobile Lab v13

Independent native Android prototype (Java/OpenGL ES 3.0), no WebView, no network permission. Not the original AMD FSR SDK and not a complete port of browser v12 or Vulkan.

Four views: native reference, held low-resolution raster, geometry-assisted LR frame generation, temporal SR + HR frame generation. Actual geometry and camera transforms are evaluated at the synthetic timestamp. Previous shaded colors are reprojected, validated against depth and object ID, and locally repaired with cheaper lighting. SR uses previous HR color, low-res current input, jitter and neighborhood clipping. The implementation uses one historical frame for FG.

Touch the mode button to isolate a view. AUTO adjusts only synthetic HR raster scale, with sustained overload/underload, cooldown and preallocated targets. It is intentionally off by default; use an isolated view to measure performance. Stress toggles camera motion. Swipe the scene to steer the camera. FPS = actual renderer callbacks per second, not a display hardware measurement; base FPS counts real cycles. BENCH runs synchronized isolated render workloads (blocks render thread temporarily by design), reports throughput without swap/vsync, not input latency. No real device measurements included.

Build via .github/workflows/mobfgsr-android.yml; debug APK is signed and published as an Actions artifact. Does not modify DirectP2P.

## v13.1
Explicit vertex/instance VBOs and fullscreen triangle VBO. Complete dummy textures for inactive samplers. Startup offscreen color readback checks native/low/SR/FG coverage; non-instanced fallback if instanced geometry is blank. Readback is startup only. Continuous jitter counter. Android driver compatibility still requires device validation.

## v14 mobile stress lab
960x432 to 2400x1080, 144–10,000 instanced objects, 12–108 triangles/object (up to 1.08M submitted triangles), 4–64 lights, 15–60 base target FPS, FG x2–x4, 16-bit IDs packed in RG8. Output scheduling is capped by reported refresh rate; new render samples and callbacks counted separately. Native, Low, FG, SR+FG, SR only and error visualization. Manual scene/resolution changes reset history and may stall; automatic 100/75 FG switch uses existing targets, with thermal status and cooldown. Android thermal status API 29+, battery temperature is not GPU temperature. Benchmark 300 samples/mode in batches of 10, isolated SR real and FG synthetic phase 60 samples each, no swap in measured interval, wall time includes submit + GPU synchronization; optional GPU elapsed query if driver accepts extension. Quality readback (4 synthetic frames) includes RGB PSNR and 8x8 luma block SSIM, bilinear low res, not live. Bench/stop cancels between batches. Not a complete v12 port or Vulkan. No hardware timing verified for this build yet.
