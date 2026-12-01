# GOLDEN PLAYER VIP 1.3 — Profile Picker & Startup UX

## Implemented in source
- Added a dedicated landscape profile picker with black/gold styling.
- Shows locally stored profiles and allows creating a named profile.
- Selecting a saved profile triggers the existing GOLDEN validation and host resolution flow.
- Startup no longer automatically starts network authentication from `ViewModel.init`; local profile state loads first, and the user selects the account to connect.
- Added an explicit `createAndActivateProfile` flow so a new profile is selected before entering its GOLDEN credentials.
- Kept per-profile credential storage and existing independent favorites/history behavior.
- Restyled the exit confirmation dialog; Exit ends the Activity while keeping profile credentials stored, and Stay dismisses the dialog.

## Important limitation
This change improves perceived startup by showing the profile chooser immediately and avoiding an unrequested network login during Activity startup. It does not yet provide offline cached catalogue playback. After profile selection, the app still validates the activation code and loads the catalogue from the assigned host. True instant home-screen restoration requires persisting a safe catalogue snapshot and defining how stale content is displayed while server validation runs.

## Validation
- Source-level wiring reviewed against the current LoginScreen callback and UserProfile model.
- Android Gradle build has not been run in this environment; run the repository GitHub Actions workflow before installing.
