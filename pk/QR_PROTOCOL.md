# QR protocol — STOIKA

The desktop application sends one QR symbol every 2 seconds.

- `STOIKA|BEGIN|N` — transfer begins; `N` is the total number of history and journal records.
- `STOIKA|PART|i|HISTORY|base64` — history record number `i`.
- `STOIKA|PART|i|JOURNAL|base64` — journal line number `i`.
- `STOIKA|END` — transfer end.

Indexes are one-based and continuous. All `history.txt` lines are sent first, followed by all `journal.log` lines. Each record is encoded as UTF-8 bytes and then Base64. After `END`, the sequence restarts. The operator stops it with «Остановить передачу».
