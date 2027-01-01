# Caption Bridge status

- Task ID: `CAPTION-BRIDGE-010`
- Owner: `caption-bridge`
- Branch: no implementation branch; review only
- Dependency: integration approval and YouTube runtime evidence
- Status: BLOCKED_PERMISSION
- Acceptance criteria:
  - Gate injection to the YouTube origin only.
  - Extract cues without changing the original player.
  - Produce immutable `CaptionCue(startMs,endMs,text)` with generation/page/tab IDs.
  - Cover origin, stale reset, cue extraction, and bridge contract in tests.
- Evidence:
  - Coordination rules received.
  - No runtime or integration approval exists.
- Handoff:
  - No `AndroidJSInterface`, `PlayerScreenView`, or live exp work.
