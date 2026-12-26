# Jav-Knowledge

Part of **Jav** ("YOU-DEVICE"). Knowledge & personality sync server: personality + facts, shared by every brain
through the proxy. Architecture: `../CLAUDE.md`. Protocol: **PROTOCOL.md**.

## Layout
```
service/src/main/kotlin/jav/knowledge/
  KnowledgeStore.kt       personality.txt + facts.txt (hand-editable, watched every 2 s), SHA-256 hash, remember/forget
  KnowledgeCapability.kt  the "knowledge" capability: get {hash} / remember / forget / list
  KnowledgeDebugScreen.kt Compose debug UI (DebugTabs from Jav-DCM): link, personality editor, facts
  Main.kt                 CLI: --dir, --proxy, --listen, --pairing, --debug-ui, --render-png
```
It is a `DcmEngine` (from `../Jav-DCM`, `includeBuild`) with one capability and platform `knowledge`: the proxy
treats it as a device. Dials the proxy by default (wss://127.0.0.1:7720/device), no listening port.

## Commands
```bash
./gradlew :service:runDebug
java -cp "$(./gradlew -q :service:printClasspath | tail -1)" jav.knowledge.MainKt --dir /tmp/kn --proxy 127.0.0.1:7720
```

## Decisions
- The server connects to the proxy; clients reach it only through the proxy (owner's design). Brains check by
  hash on every prompt; only changes cross the network.
- Plain text files, not a database: the owner can read and edit what Jav knows.
- Files (owner: a service, so no ~/.config folder): `knowledge.conf` + `knowledge-tls.p12` in the folder it runs from
  (the repo via Gradle; `--dir` to change), `data_knowledge/` next to them: `personality.txt`, `facts.txt`,
  `knowledge-changes.log`. A first start moves an old `~/.config/jav-knowledge` here and removes it.
- `knowledge.conf`, `*.p12`, `data_knowledge/` are private: gitignored. Never commit them.
- Changes (remember / forget / personality) are logged to `knowledge-changes.log`.
- Brains save facts on their own (Jav-Brain), with absolute dates; they compress the facts once per hash when
  they outgrow 1/8 of the context.
- **Releases** (owner): `./gradlew :service:createDistributable`, tar as `jav-knowledge-<v>-linux-x64.tar.gz`,
  `gh release create v<v>`; `JAV_VERSION` in service/build.gradle.kts. `--update` installs the latest release over the
  app folder (jav.link.SelfUpdate; private repo → GH_TOKEN / GITHUB_TOKEN or `gh auth token`).
