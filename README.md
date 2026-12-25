# Jav-Knowledge

Knowledge & personality sync for **Jav**, a local-first voice assistant. Keeps who Jav is (personality) and what
it knows about the owner (facts), and shares them with every brain (PC, phone…) through the proxy, Jav-CAP.

```
brains ── GET /knowledge?hash=… ──► proxy (CAP) ── knowledge.get {hash} ──► this server
       ◄── 304 unchanged / copy ───            ◄── {unchanged} / copy ────
"Jav, remember that…" → brain → proxy → knowledge.remember {fact}
```

It links to the proxy like a device (same TLS + pairing key as Jav-DCM) and offers one capability, `knowledge`.

## Run
```bash
./gradlew :knowledge:run --args="--pairing"   # first: prints the block for the proxy's cap.conf
./gradlew :knowledge:runDebug                 # with the debug window
```
Data lives in `~/.config/jav-knowledge/`: `personality.txt` (how Jav talks) and `facts.txt` (one fact per
line). Edit them by hand, in the debug window, or by voice ("Jav, remember that…", "Jav, forget…").
It dials the proxy's HTTPS port (`wss://127.0.0.1:7720/device`) by default (`--proxy host:port` for another one).

Protocol: [PROTOCOL.md](PROTOCOL.md).
