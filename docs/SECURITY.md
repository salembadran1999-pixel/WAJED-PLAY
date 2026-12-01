# Security model and limitations

- No credentials are hardcoded into the source.
- Xtream credentials and M3U/EPG URLs are encrypted at rest using AES/GCM/NoPadding with an AES-256 key in Android Keystore.
- Favourites store encrypted stream URLs and source identifiers; their lookup key is a SHA-256 digest.
- Android backup is disabled for the app data.
- The current manifest permits cleartext traffic to support older HTTP-only provider endpoints. This is a compatibility concession, not a security guarantee. HTTP exposes credentials and streams to network observers. Prefer HTTPS and consider disabling cleartext after all configured sources support HTTPS.
- No bypass of a country's laws, provider access controls, geoblocks, or app-store enforcement is attempted or promised.
- Multiple saved source credentials and profile metadata are stored as AES-256-GCM encrypted payloads using the existing Android Keystore key.
- Parental PIN is stored as a salted PBKDF2-derived hash and verified with constant-time byte comparison; the PIN itself is never persisted.
- Favourite stream URLs, watch-history stream URLs and source identifiers are encrypted before Room persistence.
- Parental category filtering is local UI filtering based on category/title metadata. It is not a substitute for provider-side content controls and cannot reliably classify mislabeled streams.
