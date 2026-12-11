# Offline commentary packs

In Settings, choose Import ZIP to install a locally available pack. This replaces only the previous imported pack. The included round and celebration effects stay available. Internet permission is not required. Only use audio you are allowed to share.

A pack is a flat ZIP with `pack.json` and only the WAV files named in the manifest. Use short mono 16-bit PCM WAV (8 to 48 kHz) clips, up to 400,000 bytes each, and no more than 64 entries in the manifest. The unpacked archive must be at most 12 MB. Use letters, digits, underscores or hyphens for IDs and audio filenames. IDs beginning with `lamma_` are reserved.

```json
{
  "name": "Table commentary",
  "dialect": "ar-PS",
  "clips": [
    {"id": "example", "category": "COMEBACK", "text": "Sample text", "file": "example.wav"}
  ]
}
```

Supported categories: `LEADER_PRAISE`, `BAD_SCORE_TAUNT`, `BIG_LOSS`, `COMEBACK`, `NEAR_WIN`, `KABOOT`, `WINNER_ANNOUNCE`, `RANDOM_BANTER`. Add several distinct clips per category for fewer repeats. The example describes a format, and is not a bundled voice pack.
