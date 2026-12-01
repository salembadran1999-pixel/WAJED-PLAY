# Upgrade notes — 0.2.0

- Room database schema advances from version 1 to 2. The included `MIGRATION_1_2` preserves existing favourites and watch-progress rows while adding profile scope and watch-history metadata.
- The default profile ID remains `default`, so existing favourites and resume-position keys continue to resolve.
- Existing encrypted `active_source` preferences are migrated into the encrypted multi-source list when no source list exists.
- Existing source credentials are not hardcoded. The login screen starts with blank credentials and can connect to a saved source from the encrypted list.
- Saved sources and profile metadata are encrypted with the existing Android Keystore AES-GCM key. Parental PIN is stored as a salted PBKDF2 hash, not plaintext.
- HTTP endpoints remain supported for compatibility, but credentials and streams are not protected in transit. Prefer HTTPS where the provider supports it.
- This update intentionally does not include the final performance optimization pass; it follows the agreed development order.
