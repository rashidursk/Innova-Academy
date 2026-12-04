# v2.3.2 Performance update

- Foreground dashboard and notice polling: 90 seconds instead of 60; manual refresh unchanged.
- Notice failure backoff up to five minutes and avoid repeated fetching of successfully loaded empty batch lists.
- Receipt preview bounded to 1000 pixels wide for A4, 800 for thermal and 2400 pixels high, preserving aspect ratio. Original PDF export and printer data unchanged.
- Clean abandoned app-owned receipt temporary files older than 24 hours on startup.
- No SQL, signing, role colors or payment logic changes.
- Android build and device benchmarks pending. Test tall thermal previews, PDF share/print, notice refresh and offline recovery.
