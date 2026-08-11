# Platform services — config, identity, entitlements

## ADDED Requirements

### Requirement: Remote app config
Clients SHALL read the `appConfig` singleton (row id `current`):
`{version, minSupportedBuild, latestBuild, updateMessage, featureFlags,
killSwitches, cohortProfiles, updatedAt}`. A client whose build <
`minSupportedBuild` SHALL enter update-required mode; `featureFlags`/
`killSwitches` SHALL be evaluated per the client's cohort. Config unreachable
SHALL mean last-cached config, never a blocked app. A `killSwitch` that names a
feature SHALL disable that feature for every cohort; a missing or `false` value
SHALL leave it enabled.

#### Scenario: Offline launch
- **WHEN** the app launches with no connectivity
- **THEN** the last cached config applies and every local feature works

#### Scenario: Update-required gate
- **WHEN** the client's build number is below `minSupportedBuild`
- **THEN** the app enters update-required mode and blocks normal use until
  updated

#### Scenario: Kill switch disables a feature
- **WHEN** a `killSwitches` entry for feature `x` is `true` in the cached config
- **THEN** feature `x` is disabled regardless of cohort or `featureFlags`

### Requirement: Identity is Appwrite Account with Google OAuth
Sign-in SHALL be Appwrite Account via Google OAuth, entered only from Settings/
Sync surfaces — never a login wall. The auth SDK persists the session in
platform-appropriate storage (secure storage on mobile, httpOnly cookie on web);
tokens SHALL never touch plain preferences or local store. Local-only usage (no
account) SHALL be fully functional forever. Identity state SHALL be exposed as
a sealed type: `signedIn(session) | signedOut`, driving every auth-gated
surface.

#### Scenario: No-account user
- **WHEN** a user never signs in
- **THEN** every capability except sync/backup works, and no auth prompt
  interrupts any flow

#### Scenario: Session survives restart
- **WHEN** the app restarts with a previously signed-in account
- **THEN** the session is restored from platform storage without re-prompting

#### Scenario: Sign-out is reachable only from Settings/Sync
- **WHEN** the user is on any non-Settings screen
- **THEN** no sign-in or sign-out affordance is shown

### Requirement: Entitlement gate is pure and fail-open
The gate SHALL be a pure function granting access whenever
`!gateEnabled || !isReleaseBuild || isOwner || isGrandfathered ||
entitlement != null`. A `status: revoked` entitlement reads as not-entitled —
lockout, not loss: the user's local data remains intact and exportable.
Entitlement state SHALL be a sealed type: `granted | required | revoked`.
Invite redemption (`invites-redeem`) binds tier + cohort; purchases arrive via
`payments-webhook` (Lemon Squeezy variant→tier map). Offerings are one-time:
Supporter $4.20, Standard $6.99, Patron $9.99.

#### Scenario: Revocation preserves data
- **WHEN** an entitlement row flips to `revoked` and the client refreshes
- **THEN** gated surfaces lock, and the local library, export, and Recently
  Deleted remain reachable

#### Scenario: Gate evaluation is offline-safe
- **WHEN** entitlement state cannot be fetched
- **THEN** the last known entitlement applies; a never-fetched state on a
  release build with the gate enabled reads as not-entitled

#### Scenario: Pure function, no side effects
- **WHEN** `EntitlementGate.evaluate(...)` is called with identical inputs
- **THEN** it returns the same result and touches no network, storage, or global
  state

### Requirement: Media acquisition seams (camera, photos, files)
The app SHALL acquire video through three typed sources — `camera`, `photos`,
`files` — each resolving to a common `VideoPickResult { localPath,
thumbnailPath, originalFileName, creationDate, fileSize, duration }` and
sharing one import pipeline (copy to managed storage + thumbnail). The
photo-library seam SHALL model permission as a sealed `PhotoLibraryAccessStatus`
= `notDetermined | restricted | denied | authorized | limited | unknown`, where
only `authorized` or `limited` allow read. Camera and files rely on the system
prompt and have no in-app permission state. Each source SHALL degrade gracefully:
unavailable capture/import disables the source with a visible notice (never a
silent no-op), and a pick cancellation returns null rather than throwing.

#### Scenario: Three sources, one result type
- **WHEN** the user records via camera, picks from photos, and imports from files
- **THEN** each returns a `VideoPickResult` and the stored asset is byte-identical
  to its source regardless of origin

#### Scenario: Photo-library denial degrades gracefully
- **WHEN** `PhotoLibraryAccessStatus` is `denied` or `restricted`
- **THEN** the photos source is disabled and offers an affordance to open system
  Settings; it never silently fails

#### Scenario: Limited authorization still reads
- **WHEN** status is `limited`
- **THEN** the photos source is enabled (read access is allowed)

#### Scenario: Cancellation is null, not an error
- **WHEN** the user dismisses the camera, photo picker, or file picker
- **THEN** the source returns null and no move is created

### Requirement: Sensors seam
The app SHALL expose a sensors seam backed by the accelerometer only (gravity
already removed), with a sealed `SensorAvailability = available | unavailable |
permissionDenied`. A `SwingDetector` SHALL recognize a sustained acceleration
arc (sliding window, configurable threshold and window size) and trigger at most
once per re-lock interval, with near-threshold haptic easing and a confirming
haptic on trigger. When the sensor is unavailable or denied, sensor-driven
features SHALL disable silently without blocking the rest of the app.

#### Scenario: Swing triggers once
- **WHEN** a sustained arc exceeds the threshold
- **THEN** `onSwing` fires, a confirming haptic plays, and the detector locks for
  the re-lock interval

#### Scenario: Sensor unavailable degrades silently
- **WHEN** `SensorAvailability` is `unavailable`
- **THEN** swing-driven features are disabled and the rest of the app works

### Requirement: Secure storage seam
The app SHALL expose a typed `SecureStorage` seam (platform secure storage on
mobile, httpOnly-equivalent on web) returning a sealed `SecureStorageResult =
ok(value) | unavailable | error`. It stores nothing by default in v1; it exists
as the contract for auth-material and sensitive tokens so that no secret ever
touches plain preferences. When the platform provides no secure storage, reads
return `unavailable` and the app falls back to SDK-managed session storage —
never a crash, never a secret written to plain storage.

#### Scenario: Absent secure storage falls back
- **WHEN** `SecureStorage.read` is called where no secure storage exists
- **THEN** it returns `unavailable` and the caller uses SDK-managed session
  storage

#### Scenario: No secret in plain preferences
- **WHEN** any module needs to persist a token
- **THEN** it goes through `SecureStorage`; plain preferences/local store never
  holds a secret

### Requirement: Share seam
The app SHALL expose a `ShareSheet` seam with `shareText({text, subject,
sharePositionOrigin})` and `shareFiles({filePaths, subject, sharePositionOrigin})`
returning a sealed `ShareResult = shared | cancelled | unavailable`. On iOS the
share sheet SHALL be presented with an app-controlled popover anchor (source
rect) so iPad presentation is deterministic; other platforms fall back to the
system share sheet. When sharing is unavailable, the call returns `unavailable`
and the app surfaces a visible notice rather than a silent no-op.

#### Scenario: Share files returns a result
- **WHEN** the user shares one or more video files and confirms
- **THEN** `shareFiles` returns `shared`; on dismiss it returns `cancelled`

#### Scenario: iOS popover is app-anchored
- **WHEN** `shareFiles` is invoked on iPad
- **THEN** the popover is anchored to the triggering control's rect

### Requirement: Notifications seam
The app SHALL expose a typed `Notifications` seam with a sealed
`NotificationPermission = notDetermined | denied | authorized | provisional`.
In v1 no feature schedules notifications; the seam exists so future reminders
request permission through one path and degrade to no-op when denied or
unavailable. A denied or unavailable permission SHALL never block the app or
throw; the feature that would notify simply stays silent.

#### Scenario: Denied notifications stay silent
- **WHEN** `NotificationPermission` is `denied`
- **THEN** any notification request is a no-op and the app continues normally

#### Scenario: Permission request is single-path
- **WHEN** a feature requests notification permission
- **THEN** it goes through `Notifications.requestPermission()` exactly once per
  the system prompt rules

### Requirement: Native-edge opportunities (AVKit, Core Haptics, sensors)
The iOS shell SHALL back the above seams through native capabilities conforming
to a `NativeCapability` protocol, each exposed to Dart over a `NativeBridge`
with MethodChannel `com.breakdex/{capability}` and optional EventChannel
`com.breakdex/{capability}/stream`. Native-edge opportunities: **AVKit** for
camera capture, video export (`AVAssetExportSession`), and thumbnails
(`AVAssetImageGenerator`); **Core Haptics** for the light/medium/heavy impact
patterns the swing detector and UI use; **Core Motion** (accelerometer) for the
sensors seam. The KMP `actual` implementations back the same typed Dart
contracts, preserving channel names and payload shapes so the shared Dart/iOS
contract stays the single source of truth.

#### Scenario: AVKit backs camera and export
- **WHEN** the camera or video-export seam is exercised on iOS
- **THEN** it routes through the native AVKit capability over
  `com.breakdex/{capability}` and returns the same `VideoPickResult` shape

#### Scenario: Haptic patterns are native
- **WHEN** the swing detector or a UI control triggers feedback
- **THEN** it plays the corresponding Core Haptics impact pattern

#### Scenario: Channel names are stable
- **WHEN** a capability is wired on both sides
- **THEN** the MethodChannel and EventChannel names match the registered
  `com.breakdex/{capability}` convention exactly
