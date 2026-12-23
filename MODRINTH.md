## ScamScreener 27.1

This release adds Minecraft `26.4.x` support and fixes a long list of edge cases, most importantly that private messages were never checked.

- added Minecraft `26.4.x` builds next to `26.3.x`, `26.2.x` and `26.1.x` (`26.4.x` needs Fabric Loader `0.20.0` or newer)
- private messages (`From [MVP+] Name: ...`) are now checked for scams; before, only guild, party and public chat was
- guild, party and public lines with unusual tags or very short names are no longer skipped
- phrases with apostrophes, contractions or umlauts are detected, custom patterns ignore upper and lower case
- your own messages no longer open alerts
- blacklist warnings show the stored score and reason, and the mute filter can no longer hide ScamScreener's own warnings
- settings, lists and review cases are safer: unreadable files are kept as `.broken` instead of being reset, and a cut emoji no longer blocks saving
- screens fit every GUI scale, and searches, filters and typed text survive resizing the window
- case review shows all messages in the right order and no longer creates duplicate cases
- uploads and the update check no longer hang when a server does not answer
- a training upload that is held back for a moderator check is no longer shown as failed
- version numbers now follow year and patch: `27.1` is the release after `2.7.0`
- `rules.json` is migrated automatically, your own values stay
