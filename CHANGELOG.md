# Changelog

All notable changes to this project are documented in this file.

## 27.1 - 2026-12-23

### Added
- Support for Minecraft `26.4.x`.

### Changed
- Version numbers now follow `<year>.<patch>`, starting with `27.1`, the release after `2.7.0`.
- Ported all screens and the profiler HUD to the `26.4` rendering API, where the mouse position comes from `GuiGraphicsExtractor` instead of method parameters.
- `26.4.x` needs Fabric Loader `>= 0.20.0` because Fabric API requires it there. The other Minecraft versions stay at `>= 0.19.3`.
- Your own chat messages are no longer screened.
- `rules.json` moves to schema version `5`. Existing files are migrated in place: only the untouched old defaults of the coercion pattern and the `100 safe` phrase are replaced, custom values stay.
- The review threshold in the runtime settings now goes from `5` to `50` in steps of `5`.
- The update check asks for the exact Minecraft version and its base version, and only reports versions that are really newer.
- Updated the build toolchain and dependencies: Gradle `9.9.4`, Fabric Loom `1.20.2`, Fabric API `0.170.1+26.4.1`, `0.170.0+26.3`, `0.161.2+26.2` and `0.155.5+26.1.2`, and Mod Menu `22.0.0-rc.3`, `21.0.3` and `20.0.5`.

### Fixed

Chat and alerts:
- Hypixel private messages (`From [MVP+] Name: ...`) never reached the scam pipeline because only `From:` was recognized.
- Player lines with a tag behind the name, a tag that contains spaces, a one- or two-letter name, or a colon in signed chat were dropped.
- Stored and exported messages lost everything before a colon the player typed.
- Blacklist warnings showed score `0` and `BLACKLIST_MATCH` instead of the stored score and reason.
- The mute filter could hide ScamScreener's own warnings, did not see through color codes, ignored upper and lower case only for ASCII letters, and skipped lines above 512 characters.
- `/ss review player` missed signed chat messages and reused an old snapshot.
- The `[Open Hub]` action did nothing, and the update notice got lost during a server switch.

Detection:
- Phrases and rules with apostrophes, contractions or umlauts could never match, and custom patterns were case-sensitive.
- The strongest matching phrase of a category now counts instead of the most similar one, and `100 safe` no longer matches unrelated text.
- Signals with a score of `0` still added their reasons, and a review threshold of `0` flagged every message.
- A failing stage no longer stops the evaluation of a message.
- The behavior, funnel and trend stores kept senders that went silent and got stuck after the system clock was set back.

Files:
- An unreadable config is kept as `<name>.json.broken` instead of being overwritten with defaults, and config files are replaced atomically.
- A single emoji that was cut in half blocked every later save of `review.json` and the training export.
- An invalid pattern in `rules.json` or a `null` reason in `review.json` crashed the game at start, and a huge context window ran out of memory.
- The v1 import kept only one player without a name, reset edited scores and reasons to those of the older text file, and deleted files it could not read.
- Players who share a name replaced or removed each other in the blacklist, and list updates dropped the UUID or the name.
- Reloading trimmed the review queue to the previous capacity, and case ids were reused after the queue was cleared.

Screens:
- Buttons no longer overlap or leave the window at any GUI scale, and long texts are cut to the space they have.
- Search texts, filters, typed names and reasons, and the selection survive resizing the window and returning from another screen.
- Auto-capture was shown as on while one of its two settings was off, and lowering the queue capacity deleted stored cases.
- Advanced settings can be set back to their default value.
- Case review: messages behind the screen edge are reachable, added messages are sorted by time without duplicates, saving an alert twice updates its case, and dismissing an empty new case stores nothing.
- Blacklist score buttons lowered higher scores and dropped the source of the entry.
- `/ss blacklist add` had no effect on whitelisted players, and UUIDs without dashes were treated as names.

Training Hub and profiler:
- Uploads, the update check and name lookups no longer wait forever for a server that does not answer, and rate-limited uploads are no longer retried.
- An upload whose cases are all held back by the content rules of the Training Hub was reported as failed and sent again. It now shows as received and held back for a moderator check.
- Exported stage reasons no longer contain UUIDs.
- The profiler counted nested phases twice.

## 2.7.0 - 2026-11-01

### Added
- Support for Minecraft `26.3.x`.

### Changed
- Ported the client integration to the `26.3` input and link APIs. Minecraft replaced GLFW with SDL, so key and mouse handling now uses `InputConstants` constants, which also changes the left mouse button value on `26.3`. The Training Hub link and `/ss profiler open` go through `ConfirmLinkScreen.confirmLinkNow` and `Blaze3D.openUri`.
- Raised the required Fabric Loader to `>= 0.19.3`.
- Updated the build toolchain and dependencies: Gradle `9.8.2`, Stonecutter `0.9.8`, Fabric Loom `1.19.3`, Mod Publish Plugin `2.2.1`, Lombok `1.18.48`, Fabric API `0.165.0+26.3`, `0.161.0+26.2` and `0.155.3+26.1.2`, and Mod Menu `21.0.0`, `20.0.3` and `18.0.2`.
- The Gradle daemon now runs on Java `25`, which Fabric Loom requires from version `1.18.1` on. Gradle provisions that JDK on first use.

## 2.6.1 - 2026-09-06

### Added
- Restored Minecraft `26.1.x` support next to `26.2.x` through a Stonecutter multi-version build (`26.1.2` and `26.2` targets).

### Changed
- Reduced the default too-good-to-be-true score from `15` to `12` so a lone `guaranteed` or `dupe` mention no longer opens a review alert by itself, while combined scam signals still cross the review threshold.
- Standalone `vc` mentions no longer count as external-platform pushes. Existing `rules.json` files are migrated to schema version `4`, upgrading the old default pattern in place while keeping other customizations.
- Updated the build toolchain and dependencies: Gradle `9.7`, Stonecutter `0.9.7`, Lombok `1.18.46`, JUnit `6.1.3`, Fabric API `0.156.0+26.2`, and Mod Menu `20.0.1`.
- CurseForge uploads are now marked client-only.

### Removed
- Removed the unused legacy trend escalation bonus settings, their advanced-settings entries, and the `trend.wave_escalation` training mapping.

### Notes
- The September training bundle again contained reposted Skyblocker helper lines flagged by the trend wave. Those captures come from pre-2.5 clients that still used the old wave scoring. Replaying them against the current pipeline confirms they are filtered before the pipeline or score `0`, even with the trend stage enabled, and a regression test now covers prefix-stripped variants such as `300 Score Reached!`.

## 2.6.0 - 2026-07-09

### Added
- Support for Minecraft `26.2.x`.

### Changed
- Updated the client GUI and HUD integration to the `26.2` Minecraft client API so ScamScreener screens, command-opened screens, and the profiler HUD keep working on the new version.
- Refined account-data detection so plain mentions such as `otp` or `password` receive only a low score, while direct credential requests retain the strong account-data score.
- Adjusted cross-sender trend scoring to add one point per other sender up to five other senders, then use a fixed `+6` wave score from six participating players.
- Known Discord security-warning messages no longer receive suspicious-link or external-platform points, while normal Discord invitations remain unchanged.

## 2.5.2 - 2026-07-05

### Changed
- Reposted mod/helper callouts that arrive through visible player chat lines are now classified as `SYSTEM_PLAYER` instead of plain `PLAYER`, so they stay out of the scam pipeline while still preserving that they were forwarded by a player line.

### Fixed
- Wrapped helper lines such as `[Skyblocker] The livid color is LIME`, `[Skyblocker] 300 Score Reached!`, and `[Skyblocker] We only have 4 crypts out of 5, we need more!` no longer open scam-review cases because they are reclassified before player-chat pipeline entry.

## 2.5.1 - 2026-07-04

### Changed
- Tightened `TrendStage` so cross-sender repeat scoring now only applies to messages that already look like directed scam pitches instead of generic repeated public chat.

### Fixed
- Added a central pre-pipeline player-message filter for repeated mod helper callouts that are reposted through normal player chat, including Livid-color lines and `0 (0.00%)`.
- Preserved the installation-local `trainingClientId` when outdated or unversioned `runtime.json` files are replaced during schema-version normalization.

## 2.5.0 - 2026-06-30

### Changed
- Raised the default pipeline review threshold from `1` to `15` so tiny heuristic hits no longer open review alerts by themselves.
- Disabled the `TrendStage` by default and tightened its fallback defaults for shorter history, longer minimum message length, and much lower repeat-wave scoring.
- Tightened `BehaviorStage` burst defaults so only longer messages inside a shorter time window count toward burst-contact noise scoring.
- Reduced the default `external platform`, `trust`, and `external after contact` scores to cut false reviews from generic Discord or trust wording.
- Tightened the fuzzy `join my discord` phrase threshold and reduced its score so unrelated phrases such as `join my island` no longer match as easily.
- Reduced the fuzzy `trust me` similarity score to keep casual trust wording from double-counting too aggressively.

## 2.4.3 - 2026-05-25

### Fixed
- Added an early pipeline bypass for specific dungeon helper messages that are visible as normal player chat lines, including `[Skyblocker] 300 Score Reached!`, `[Skyblocker] 270 Score Reached!`, `Prince dead!`, and `Mimic dead!`.
- Added a targeted bypass for `[Skyblocker] We only have n crypts out of 5, we need more!` when `n` is between `0` and `4`, so these reposted mod callouts no longer trigger scam analysis.

## 2.4.2 - 2026-05-24

### Fixed
- `CHAT` callback messages that carried sender metadata from Fabric or companion mods no longer bypass visible-line system detection.
- Mod-prefixed system lines such as `[Skyblocker] ...` are now kept out of the scam-detection pipeline even when the callback also exposes a sender name.
- Training Hub review cases no longer accidentally include these misclassified mod/system lines as player-authored trigger messages.

## 2.4.1 - 2026-05-19

### Added
- Periodic local Training Hub upload reminder that appears once more than 5 reviewed `SAFE`/`RISK` cases are saved and repeats every 30 minutes.
- Clickable reminder actions for `[upload]` and `[don't show again]`.
- Review-settings toggle for enabling or disabling the Training Hub upload reminder.

### Changed
- The in-game Training Hub screen now shows the full local client ID and lets the player copy it with one click.
- Manual Training Hub uploads now postpone the next reminder window instead of allowing an immediate repeat reminder.
- Client command help now includes the new `training upload` and `training reminder` actions.

## 2.4.0 - 2026-05-13

### Added
- Anonymous Training Hub upload integrity handshake via SHA-256 payload and client-id hash headers.
- Optional local Training Hub integration test against `http://128.0.0.1/` that skips automatically when the local test site is unavailable.

### Changed
- Removed the old in-mod ScamScreener account login flow for Training Hub uploads.
- Training Hub uploads now authenticate directly with the installation-local `trainingClientId` instead of an in-memory user session.
- The in-game Training Hub screen is now a minimal anonymous upload UI that shows the local client ID, export file path, and reviewed case count.
- Main-screen, review-screen, and documentation text now describe the anonymous `trainingClientId` upload flow and later web-side account linking.

### Removed
- Legacy Training Hub username/password inputs, login/logout buttons, and runtime upload session handling from the mod.

## 2.3.4 - 2026-04-29

### Changed
- Rule and funnel regex checks now reuse cached pattern matches per chat event instead of repeating the same regex work across stages.

### Fixed
- Inbound chat callbacks that only expose the sender through Fabric message params now still enter the scam pipeline as `PLAYER` chat messages.

## 2.3.3 - 2026-04-21

### Fixed
- Education follow-up messages now link to the moved Community Wiki scams page at `https://hypixelskyblock.minecraft.wiki/w/Scams`.
- The education help hover text no longer references Fandom and now labels the destination as `Community Wiki`.

## 2.3.2 - 2026-04-19

### Added
- Blacklist entries added by player name now resolve the player's UUID asynchronously in the background and persist it once the lookup succeeds.

### Changed
- Runtime-backed API queries now return the current state when called again instead of exposing only the initialization state.
- Returned API list and entry values remain snapshots, so companion mods must query again to observe later changes.

## 2.3.1 - 2026-04-09

### Fixed
- Removed the published `MarketGuard` dependency metadata again so `MarketGuard` can depend on `ScamScreener` without a circular Fabric dependency.

## 2.3.0 - 2026-04-05

### Added
- `MarketGuard` is now declared as a required dependency for supported Fabric releases.

## 2.2.1 - 2026-03-30

### Added
- Integrated the Training Hub directly into the main screen and review screen.
- In-game ScamScreener account login and upload flow for reviewed `SAFE` and `RISK` cases.
- Stable per-installation `trainingClientId` handling for deterministic exported case IDs.
- Restored education follow-up messages and the `/scamscreener edu disable <messageId>` command.
- Added tests for Training Hub session parsing, education follow-up handling, and deterministic training export IDs.

### Changed
- Training export now writes canonical LF-based JSONL output so duplicate detection stays consistent across systems.
- Training Hub now explains in-game data handling more clearly, including password, session, and local reviewed-case behavior.
- Main and review contribution actions now open the in-game Training Hub instead of the old external-link flow.
- Training Hub version display now resolves from the actual Fabric mod metadata.

### Fixed
- Training Hub form labels and inputs no longer overlap.
- Placeholder text in Training Hub fields no longer stays on top of typed input.
- The warning about Minecraft credentials is now highlighted in red.

## 2.1.3 - 2026-03-26

### Added
- Runtime loading of external `PipelineContributor` stages from the `scamscreener-pipeline` Fabric entrypoint.
- Direct `Review Case` button on the `Alert Rule Details` screen.

### Changed
- Risk warning action labels now show `[review]` instead of `[manage]` while keeping the existing `/scamscreener review manage <alertId>` command path for compatibility.
- Versioned config loading now uses a smaller direct store implementation instead of the older generic migration wrapper.
- Internal review, list, and pipeline-state code was simplified by removing unused wrappers and dead abstraction layers.
- `1.21.10` release metadata now uses the `_EOL` suffix in the publish title.

### Fixed
- The public pipeline extension API is now actually wired into runtime pipeline construction instead of existing only as an exposed contract.
- Alert detail flow no longer requires going back through the review queue before opening the case editor.

## 2.1.0 - 2026-03-13

### Added
- Live client-thread profiler HUD with `/ss profiler`, `/ss profiler on`, and `/ss profiler off`.
- Optional Tango Web API integration for `/ss profiler open`.
- Clickable missing-dependency message that points users to Tango Web API on Modrinth when the web profiler is requested without the mod installed.
- Browser profiler page with rolling metrics, lifetime averages, phase breakdown, recent event log, reset action, and connection-state indicators.
- `.sspp` (`scamscreener performance profile`) export from the web profiler for developer analysis.
- Profiler instrumentation around inbound chat callbacks, message classification, pipeline stages, decision dispatch, review capture, client messages, sounds, mute filtering, and queued UI work.
- Metrics screen toggle for the profiler HUD.
- Public runtime settings API for other mods covering `pingOnRiskWarning`, `pingOnBlacklistWarning`, and `alertMinimumRiskLevel`.
- Public config schema API for exposing the current runtime/rules/whitelist/blacklist/review config versions to companion mods.
- Dedicated developer API guide in `API.md` with integration examples for Fabric mods.

### Changed
- The web profiler phase breakdown now uses lifetime averages since profiler start instead of rebuilding rows from a short-lived rolling window.
- Web profiler refresh interval is now `1000 ms`, and the `Recent Event` / `Phase Breakdown` panels use fixed-height scroll regions.
- Profiler disable now hard-stops recording and clears retained samples and recent profiler events.
- Config persistence now runs through a shared single-threaded async file worker.
- Training export now starts immediately and finishes in the background.
- Client-thread message processing does less duplicate work through earlier ingress filtering, single-pass visible-line classification, cached normalized/similarity/fingerprint fields on `ChatEvent`, sender-indexed recent-chat lookups, and fingerprint-indexed trend lookup.

### Fixed
- Senderless `CHAT` messages from other mods are classified before pipeline entry instead of being treated as player chat.
- Local ScamScreener warning echoes no longer re-enter the chat listener and null out the current pipeline decision.
- Metrics/profiler screen layout overlap around the profiler controls.
- Web profiler connection state and lifetime summary behavior when the profiler is disabled.
- Additional false processing and small lag spikes from system-style or mod-generated chat lines, especially on noisier SkyBlock screens.

## 2.0.2 - 2026-03-10

### Added
- `/ss enable` and `/ss disable` commands to toggle ScamScreener without removing the mod.
- Join-time disabled notice with a clickable re-enable action.
- Join-time Modrinth update notification with clickable link and changelog hover preview.
- Manual chat inspection harness for quickly checking how pasted chat lines are classified.
- Central config schema registry and migration documentation under `config.migration`.

### Fixed
- Only validated player messages enter the scam pipeline; system, unknown, and ignored lines are skipped.
- Mod/system-prefixed lines such as `[Skyblocker] ...` no longer trigger risk checks.
- Invalid player-like formats such as `[VIP] Sam: hi` or `From: Server Team: ...` are ignored instead of analyzed.
- Public player chat parsing now accepts an optional emblem token between level/rank metadata and the player name.
- Reduced false positives from bare `call` and standalone urgency signals in the rule/similarity stack.

### Changed
- Default visible alert threshold is now `MEDIUM` instead of `LOW`.
- Config schema versions are now managed centrally via `ConfigSchema`.
- Older or unversioned v2 config files are replaced with the current default config on load.

### Migration Notes
- Legacy v1 whitelist/blacklist import still runs once before normal config loading.
- Imported v1 whitelist/blacklist data is written as current-version v2 config, so it survives the strict version gate.
- Existing old or unversioned v2 files do not merge forward; they are replaced by current defaults.

## 2.0.1 - 2026-03-09

### Fixed
- Hardened chat classification so system-style messages are ignored correctly and no longer produce false alerts.

## 2.0.0 - 2026-03-06

Full transition from `legacy-v1` to `v2`.

### Scope (legacy-v1 -> v2)
- 385 files changed.
- 21,410 insertions and 23,314 deletions.
- Core architecture rewritten across runtime, pipeline, UI, command, config, and test layers.

### Added
- New runtime container and startup wiring (`ScamScreenerRuntime`, `ScamScreenerMod`).
- New typed config model with dedicated stores:
  - `runtime.json`, `rules.json`, `review.json`, `whitelist.json`, `blacklist.json`.
- New modular detection pipeline architecture:
  - engine + factory (`PipelineEngine`, `ScamScreenerPipelineFactory`)
  - stages: `PlayerListStage`, `RuleStage`, `LevenshteinStage`, `BehaviorStage`, `TrendStage`, `FunnelStage`, `ContextStage`, `MuteStage`
  - stage/rule data model (`ChatEvent`, `PipelineDecision`, `StageResult`, `RuleCatalog`, `SafeRegex`).
- New runtime state stores:
  - `BehaviorStore`, `TrendStore`, `FunnelStore`, `PipelineStateStore`.
- New list domain model and API events:
  - in-memory `Whitelist`/`Blacklist`
  - events: `WhitelistEvent`, `BlacklistEvent`, `PipelineDecisionEvent`.
- New command architecture:
  - unified `/scamscreener` handler with settings, debug, list, and review/export commands.
- New GUI system:
  - shared base screens and list widgets
  - dedicated screens for settings, rules, runtime, message settings, metrics, whitelist, blacklist, and case review.
- New review workflow:
  - review queue store and entities (`ReviewStore`, `ReviewEntry`, `ReviewCaseMessage`, `ReviewVerdict`)
  - review capture/action handling and alert context registry.
- New training export stack:
  - canonical JSONL export `training-cases-v2.jsonl`
  - stable mapping IDs (`stage.*`, `reason.*`, `stage.*::reason.*`)
  - `TrainingCaseV2`, `TrainingCaseV2Mapper`, `TrainingCaseMappings`, `TrainingCaseExportService`.
- New developer tooling:
  - `scripts/auto_tune_pipeline.ps1`
  - expanded audit/docs files (`V1_RULE_AUDIT.md`, `GAP_LIST.md`, new review/training docs).
- Expanded CI/security baseline:
  - Dependabot configuration
  - server security workflow.
- New one-time v1->v2 config migration:
  - imports legacy whitelist/blacklist files on first v2 start
  - writes migration marker `.v1-to-v2-migration.done`
  - deletes legacy v1 config folder artifacts after migration.

### Removed
- Legacy local-AI training/model stack:
  - local scorer/trainer/model update services and related commands/scripts.
- Legacy command-per-file structure under `commands/`.
- Legacy parser/location/lookup/security utility stacks that v2 no longer uses.
- Legacy pipeline model (`Detection*`, `Signal*`, old scoring chain).
- Legacy GUI package and deprecated screens/routes.
- Legacy UI text/resources under `assets/scam-screener/`.
- Legacy feature-documentation tree under `docs/features/`.
- Legacy training upload flow in the mod:
  - `trainingUpload` runtime option
  - `/scamscreener review upload`.
- Legacy in-repo Training Hub server stack from release scope.

### Changed
- Packaging and namespacing cleanup:
  - resource namespace moved to `assets/scamscreener`.
- Build/publish setup refreshed for v2 release flow.
- Review persistence sanitization now removes UUID identity from exported review payloads.
- Whitelist/blacklist persistence remains UUID-capable by design.
- Training contribution buttons in GUI are intentionally disabled until Training Hub relaunch.
- Main screen now shows explicit "coming soon" Training Hub note.

### Migration Notes
- On first startup of v2, legacy files are migrated when present:
  - whitelist: `scamscreener-whitelist.json`, `scam-screener-whitelist.json`
  - blacklist: `scamscreener-blacklist.json`, `scam-screener-blacklist.json`
  - legacy text fallback: `scam-screener-blacklist.txt`.
- Search locations include `config/`, `config/scamscreener/`, `config/scam-screener/`, and `config/scamscreener-v1/`.
- Existing v2 target files are never overwritten.
