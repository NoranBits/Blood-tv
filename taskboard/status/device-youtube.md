# Authorized device YouTube status

- Task ID: `DEVICE-YOUTUBE-009`
- Owner: `player-translation`
- Branch: dedicated worktree/branch based on exp latest
- Dependency: explicit user authorization and a usable device/emulator
- Status: BLOCKED_PERMISSION
- Acceptance criteria:
  - Desktop playback works.
  - Fullscreen enter/exit works.
  - Hungarian caption menu selection works or exact blocker is recorded.
- Evidence:
  - No runtime authorization or target is available.
  - Cloud/Linux has no Windows Android SDK mount or emulator path.
- Handoff:
  - No public push, CI, PR, publish, merge, master edit, or exp edit.
