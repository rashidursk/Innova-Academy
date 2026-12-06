# v2.6.9 — Profile performance
- Existing profile photos: direct authenticated GET instead of list + GET, with missing-object fallback.
- Photo crop preview debounced by 90 ms and calculated off the UI thread; save uses current crop values.
- Release intermediate bitmaps when they are not reused; bound PDF photo decoding.
- Private document gallery shows 20 entries initially, then expands on demand. Metadata is still fetched in full.
- Smaller document preview bitmaps (800px PDF width, 1000px image maximum).
- No new migration; keep v2.6.8 pending migration. Signing unchanged.
- Android build and device performance measurements pending. Verify absent photos, forbidden access, crop save, large gallery and multipage PDF.
