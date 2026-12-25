# Jav-Knowledge

Part of **Jav** ("YOU-DEVICE"). Knowledge & personality sync server: personality + facts, shared by every brain
through the proxy. Architecture: `../CLAUDE.md`. Protocol: **PROTOCOL.md**.

## Layout
```
knowledge/src/main/kotlin/jav/knowledge/
  KnowledgeStore.kt       personality.txt + facts.txt (hand-editable, watched every 2 s), SHA-256 hash, remember/forget
  KnowledgeCapability.kt  the "knowledge" capability: get {hash} / remember / forget / list
  KnowledgeDebugScreen.kt Compose debug UI (DebugTabs from Jav-DCM): link, personality editor, facts
  Main.kt                 CLI: --dir, --proxy, --listen, --pairing, --debug-ui, --render-png
```
It is a `DcmEngine` (from `../Jav-DCM`, `includeBuild`) with one capability and platform `knowledge`: the proxy
treats it as a device. Dials the proxy by default (wss://127.0.0.1:7720/device), no listening port.

## Commands
```bash
./gradlew :knowledge:runDebug
java -cp "$(./gradlew -q :knowledge:printClasspath | tail -1)" jav.knowledge.MainKt --dir /tmp/kn --proxy 127.0.0.1:7721
```

## Decisions
- The server connects to the proxy; clients reach it only through the proxy (owner's design). Brains check by
  hash on every prompt; only changes cross the network.
- Plain text files, not a database: the owner can read and edit what Jav knows.
- `knowledge.conf`, `*.p12`, `personality.txt`, `facts.txt`, `knowledge-changes.log` are private: gitignored.
- Changes (remember / forget / personality) are logged to `knowledge-changes.log`.
- Brains save facts on their own (Jav-Brain), with absolute dates; they compress the facts once per hash when
  they outgrow 1/8 of the context.
