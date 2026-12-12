# Release verification

The repository CI checks only. It neither signs nor publishes. An unsigned build is not an installable release. Publisher credentials and keys do not belong in source control.

Before publishing, run the following on hardware or a supported emulator with a signed test artifact that is separate from the publisher key:

- Launch under default Arabic, switch to English without restarting the phone, and switch back. Check reading direction, elongated player names, keyboard and all dialogs.
- Disable network access. Create two sessions, record validated deals, force stop, reopen and verify each session resumes at its last completed round.
- Undo several rounds, restart, redo them, and check positions, active contracts, scoreboard and audit history.
- Export from Settings, import on a clean installation and confirm IDs remap, scores, rounds, history and custom rules survive; import malformed or truncated data and verify no records changed.
- Compare a known score history against paper scenarios in `scoring-sources.md`. Cover ties, a failed 13, kaboot, doubling, and four full Trix kingdoms.
- Verify the release signature and checksum independently before making an installer available.
