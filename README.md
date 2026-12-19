# LOA Assistant

Android helper for the "Исследование руин" event in League of Angels: Возвращение.

## Current prototype
- Accessibility-service gesture runner.
- Configurable screen coordinates for 6 kingdom tiles, 10 question-mark targets, the "Получить все" button, and reward-window close point.
- Waits 8 seconds between question-mark taps.
- Repeats through six kingdoms and uses Back navigation after reward dismissal.

## Important limitations
This is a coordinate-driven prototype, not image recognition. The user must calibrate all coordinates for their device and game layout. Do not start until coordinates are checked on the actual game screen. The current script assumes the same 10 question-mark positions and collect/reward positions in each kingdom. It has not yet been validated against the live game; stop it if the game layout differs.
