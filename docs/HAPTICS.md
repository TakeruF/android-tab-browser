# Haptic feedback

Nagi uses brief, action-oriented Compose/platform haptics. It does not request
the Vibrate permission, create custom vibration patterns, or override Android's
touch-feedback settings. Device support and perceived strength vary by hardware.

| Interaction | Feedback |
| --- | --- |
| Touch/stylus starts lifting a tab or Favorite | One standard LongPress pulse |
| Hold a pinned shortcut to open its menu | Compose's existing LongPress pulse, without an additional app pulse |
| Touch Pin/Unpin in the phone tab menu or shortcut manager | ToggleOn / ToggleOff |
| Touch a Settings switch | ToggleOn / ToggleOff |

Switch feedback acknowledges the user's action, including an action that opens
an existing confirmation dialog; it does not report completion of an async save.
No feedback is emitted from repository or preference observations. Normal page,
tab and Favorite taps, search input, scrolling, drag motion, drop and cancellation
do not gain extra pulses. Native text-selection and WebView feedback stay owned
by Android/Compose.

Custom drag feedback excludes mouse input. Explicit toggle feedback observes a
completed touch/stylus click without consuming its pointer events. Mouse,
keyboard and accessibility activation retain their actions without an added
toggle pulse. Repeated app pulses from the same control are limited to one per
150ms; suppressed pulses are discarded rather than queued. Compose handles
platform-version fallbacks for the semantic feedback types.

`NagiHapticsTest` checks pulse limits and input filtering. `HapticsUiTest` records
requests to `LocalHapticFeedback` while exercising the real shortcut and Settings
components. Emulator tests prove dispatch and unchanged interactions, not the
physical feel or OEM implementation. The local comparison APK should be tried
on hardware for strength and comfort.

See Android's [haptic feedback API](https://developer.android.com/develop/ui/views/haptics/haptic-feedback)
and [design principles](https://developer.android.com/develop/ui/views/haptics/haptics-principles).
