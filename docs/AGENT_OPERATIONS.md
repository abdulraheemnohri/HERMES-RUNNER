# Agent operations layer

This milestone adds an app-private task journal, conservative capability registry,
provider credential adapter, and a CLI controller. These are orchestration
primitives. They do not make the Hermes CLI available until the runtime gate passes.

## Task journal

Task metadata is stored in a bounded Properties journal under app-private storage.
Writes use a temporary file and rename. Output is truncated to 32 KiB per task.
Credentials and authorization headers must never be written to this journal.

## CLI bridge

The controller starts the verified Hermes CLI using ProcessBuilder argument arrays.
A user message is passed as one argument; it is not interpolated into a shell
command. Only one request is accepted at a time. Cancellation terminates the
supervised process. Exact upstream CLI argument compatibility must be checked
against the pinned Hermes revision before enabling this bridge in production.

## Providers

Provider API keys are stored through the Android Keystore-backed SecretVault.
This layer intentionally does not persist provider secrets in plain text and
does not yet configure the upstream Hermes provider file. A future adapter must
write credentials only into the upstream-supported secure config path and
redact all diagnostics.

## Capability policy

Python, Hermes CLI, Node, MCP, memory, and gateway remain unavailable until
their runtime/dependency requirements are actually integrated and tested.
Update a capability only after evidence exists. UI presence is not evidence.
