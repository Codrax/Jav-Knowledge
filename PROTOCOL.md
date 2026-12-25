# Knowledge server protocol (v0.1)

Link to the proxy: the device link of Jav-DCM (TLS, pairing key, either side dials; `../Jav-DCM/PROTOCOL.md`).
Platform `knowledge`, one capability `knowledge`:

| action | args | result |
|---|---|---|
| `knowledge.get` | `hash?` | `{unchanged: true, hash}` when `hash` is current, else `{hash, personality, facts[], updatedAt}` |
| `knowledge.remember` | `fact` | `{remembered, already, facts}` (a fact is one sentence, 3–300 chars; duplicates ignored) |
| `knowledge.forget` | `fact` | `{forgot: [...]}`: every fact containing that text; error if none |
| `knowledge.list` | – | `{facts: [...]}` |
| `knowledge.set` | `personality?, facts?: [..]` | `{hash, facts}`: replaces them (Javy's Customize page; brains hide it from the model) |

`hash`: first 12 bytes (hex) of SHA-256 over the personality and the facts. The proxy keeps the last copy, asks
at most every 3 s and answers brains with 304 while the hash is unchanged (`../Jav-CAP/PROTOCOL.md`).
Brains never see `get`/`list` as model actions; `remember`/`forget` they use on their own.
