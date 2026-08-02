# Platform services — config, identity, entitlements

## ADDED Requirements

### Requirement: Remote app config
Clients SHALL read the `appConfig` singleton (row id `current`):
`{version, minSupportedBuild, latestBuild, updateMessage, featureFlags, killSwitches, cohortProfiles, updatedAt}`.
A client whose build < `minSupportedBuild` SHALL enter update-required mode;
`featureFlags`/`killSwitches` SHALL be evaluated per the client's cohort. Config
unreachable SHALL mean last-cached config, never a blocked app.

#### Scenario: Offline launch
- **WHEN** the app launches with no connectivity
- **THEN** the last cached config applies and every local feature works

### Requirement: Identity is Appwrite Account with Google OAuth
Sign-in SHALL be Appwrite Account via Google OAuth, entered only from Settings/
Sync surfaces — never a login wall. Sessions SHALL be stored in platform secure
storage on mobile and httpOnly cookies on web; tokens SHALL never touch
plain preferences or localStorage. Local-only usage (no account) SHALL be fully
functional forever.

#### Scenario: No-account user
- **WHEN** a user never signs in
- **THEN** every capability except sync/backup works, and no auth prompt interrupts any flow

### Requirement: Entitlement gate is pure and fail-open
The gate SHALL be a pure function granting access whenever
`!gateEnabled || !isReleaseBuild || isOwner || isGrandfathered || entitlement != null`.
A `status: revoked` entitlement reads as not-entitled — lockout, not loss: the
user's local data remains intact and exportable. Invite redemption
(`invites-redeem`) binds tier + cohort; purchases arrive via `payments-webhook`
(Lemon Squeezy variant→tier map). Offerings are one-time: Supporter $4.20,
Standard $6.99, Patron $9.99.

#### Scenario: Revocation preserves data
- **WHEN** an entitlement row flips to `revoked` and the client refreshes
- **THEN** gated surfaces lock, and the local library, export, and Recently Deleted remain reachable

#### Scenario: Gate evaluation is offline-safe
- **WHEN** entitlement state cannot be fetched
- **THEN** the last known entitlement applies; a never-fetched state on a release build with the gate enabled reads as not-entitled
