# Workspace files and chat history
WorkspaceFiles provides bounded UTF-8 read/write/list/delete operations restricted to a canonical workspace root. It rejects traversal and oversized text operations. This is an app-private workspace API, not broad storage permission.
ConversationRepository retains up to 500 transcript lines, each capped at 32KB. Do not store secrets or binary files.
SAF import/export integration is not yet implemented.