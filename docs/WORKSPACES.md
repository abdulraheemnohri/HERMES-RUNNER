# Workspace storage

HERMES-RUNNER now has an app-private workspace registry in
`filesDir/workspaces/`. Each workspace has a generated UUID directory with
`home/`, `tmp/`, and a small metadata file containing its display name.

## Security boundary

- Workspace names are display metadata, not filesystem paths.
- IDs are UUID-shaped and resolved only through the registry.
- Canonical-path checks keep resolved workspaces beneath the app-private root.
- No broad storage permission is requested.
- This is not yet a Storage Access Framework (SAF) document-tree integration.
  External folders must not be accepted as raw path strings; SAF support must
  retain and validate persisted URI grants.

The current milestone provides the storage primitive and unit tests. The next
UI milestone should add workspace creation/selection, active-workspace
persistence, and an explicit SAF picker for users who want external documents.
