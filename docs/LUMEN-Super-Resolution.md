# LUMEN Super Resolution — RC4.1

Status: planned engineering spike and release acceptance criteria. No inference engine, weights, new permission or UI feature has been added yet.

## Goal
Actual learned single-image super-resolution (SISR), not a resize, sharpening filter or artificial DPI change. The network predicts additional spatial detail from a public still image. Predicted texture is not guaranteed to reproduce the original scene; do not describe it as exact restoration.

## User experience
Editor > Mejorar resolución / Enhance resolution. Native LUMEN tokens, explicit 2× width and height initially; 4× only when memory, latency and quality justify enabling it. Show input/output dimensions, estimated output pixels, processing progress and cancel. Compare the same region at matched magnification before/after, with pan/zoom. Use a representative full-resolution crop for preview, label it as a preview, and never upscale the reduced viewer bitmap for final export. Preserve current editing adjustments; export an independent JPEG or PNG via MediaStore, never overwrite the original. Strip location metadata by existing export policy. No uploads, account, remote inference or internet permission; model and runtime are packaged locally if redistribution is cleared.

## Candidate engines and gating
- Real-ESRGAN general x4v3: smaller RGB restoration model for real-world images; native 4×, 2× via resampling of the genuine neural 4× result. Candidate, not an approved dependency. Original source: https://github.com/xinntao/Real-ESRGAN and https://github.com/xinntao/Real-ESRGAN/blob/master/docs/model_zoo.md . BSD-3 code license does not by itself establish a separate grant for the downloaded weights; see https://github.com/xinntao/Real-ESRGAN/issues/1018 . Do not redistribute weights until provenance/rights verified.
- ncnn CPU/Vulkan candidate (https://github.com/Tencent/ncnn), or a local Android inference runtime compatible with both arm64-v8a and armeabi-v7a; benchmark CPU vs GPU on real devices, no cloud compilation. Keep Rust library and existing functionality intact.
- Alternative baseline: ONNX Model Zoo sub-pixel CNN (https://huggingface.co/onnxmodelzoo/super-resolution-10), declared Apache-2.0, native 3× luminance reconstruction, verify model provenance and shape before use. Not equivalent to general RGB restoration; evaluate, do not silently substitute.
- Record exact model version, SHA-256, model redistribution license, notices, preprocessing, tensor shapes, color order and runtime version. No unpinned downloads or runtime model downloads.
- Current APK verifier accepts only libgallery_core.so for both ABIs. Any new library must be individually justified, added to exact ABI/ELF allowlist and tested (including forbidden extra libraries), with dependency inventory and notices. Preserve permission allowlist and build locally in Docker. No GitHub Actions.

## Processing and memory
Source identity recheck; decode original orientation and sRGB, render edits in existing order, then infer on tiles with overlapping context and bounded memory. Crop padding and stitch without seams. Preserve alpha separately when supported; otherwise reject transparencies explicitly rather than silently lose them. Derive dimensions from full-resolution edited crop, not preview. Use checked 64-bit arithmetic for width×scale, height×scale and output pixels. Existing export bounds 24 MP and heap checks remain until a safe tiled/streaming output implementation is validated. Reject insufficient memory and offer a smaller factor rather than silently shrinking or using interpolation. Run outside UI thread, cancel between tiles, release resources and never publish partial rows. Respect permission revocation, activity closure and MediaStore pending-row cleanup.

## Acceptance tests (before marking RC4.1 implemented)
1. Actual trained model inference runs in airplane mode. A missing/corrupt model or unsupported runtime yields a clear error, not a resize fallback.
2. 800×600 → 1600×1200 for 2×; 3200×2400 for 4× if enabled. Exact output dimensions verified after JPEG/PNG encode, and source hash unchanged.
3. On public, licensed reference images downsampled with known degradation, compare same-size bicubic/Lanczos vs model using PSNR/SSIM on a fidelity set plus blind visual review of natural details and compression artifacts; document tradeoffs. No claim of universal improvement from a single sample.
4. Real-world photographs, screenshots, text, collectible textures, faces and high-contrast edges: review hallucinations, oversharpening and seams at 100%; do not add separate generative face reconstruction by default.
5. Tile-boundary and edge tests (odd dimensions, tiny files, EXIF rotation, transparent PNG, high resolution). Cancellation, low-memory, corrupt media, permissions, no partial files, no source mutation.
6. Record time, peak memory, output size, APK size and device/ABI on both architectures. 4× is gated independently; never claim device performance from a host benchmark.
7. ES/EN, all themes and accessible progress controls, before/after interaction, preserve crop/color/curve adjustments and existing export regression checks.

RC4 remains independently compilable until a verified model/runtime integration exists. RC4.1 is not approved for merge or publication on the basis of this design alone.
