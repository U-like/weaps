# MobFGSR Mobile Lab v13

Independent native Android prototype (Java/OpenGL ES 3.0), no WebView, no network permission. Not the original AMD FSR SDK and not a complete port of browser v12 or Vulkan.

Four views: native reference, held low-resolution raster, geometry-assisted LR frame generation, temporal SR + HR frame generation. Actual geometry and camera transforms are evaluated at the synthetic timestamp. Previous shaded colors are reprojected, validated against depth and object ID, and locally repaired with cheaper lighting. SR uses previous HR color, low-res current input, jitter and neighborhood clipping. The implementation uses one historical frame for FG.

Touch the mode button to isolate a view. AUTO adjusts only synthetic HR raster scale, with sustained overload/underload, cooldown and preallocated targets. It is intentionally off by default; use an isolated view to measure performance. Stress toggles camera motion. Swipe the scene to steer the camera. FPS = actual renderer callbacks per second, not a display hardware measurement; base FPS counts real cycles. BENCH runs synchronized isolated render workloads (blocks render thread temporarily by design), reports throughput without swap/vsync, not input latency. No real device measurements included.

Build via .github/workflows/mobfgsr-android.yml; debug APK is signed and published as an Actions artifact. Does not modify DirectP2P.

## v13.1
Explicit vertex/instance VBOs and fullscreen triangle VBO. Complete dummy textures for inactive samplers. Startup offscreen color readback checks native/low/SR/FG coverage; non-instanced fallback if instanced geometry is blank. Readback is startup only. Continuous jitter counter. Android driver compatibility still requires device validation.
