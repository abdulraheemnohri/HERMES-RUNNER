# Remaining-phase implementation snapshot

This milestone adds a confined workspace text-file API, UI for open/edit/save/delete of text files, Android document picker import/export, and a bounded persisted chat transcript.

## File safety
- WorkspaceFiles canonicalizes all paths and restricts operations to the workspace root.
- UTF-8 text only. Default limits: 1 MB read/write.
- Import uses Android OpenDocument; export uses CreateDocument. File content is read/written through ContentResolver.
- Directories can be listed at workspace root; the UI currently exposes top-level listing only.

## Session history
- Transcript persists locally in app-private Properties storage, capped to 500 lines.
- Task journal remains separate. Provider secrets must never be recorded in either history.

## Still blocked / not delivered
- Runtime payload build and signed release assets; no production manifest/key configured.
- Device-side execution verification, background service, notifications and advanced approvals.
- Recursive file browser, binary file handling, SAF tree grants, document sync, multi-session separation.
- Automated build verification of the newest changes until CI finishes.
