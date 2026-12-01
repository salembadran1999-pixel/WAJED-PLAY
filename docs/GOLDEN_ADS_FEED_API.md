# GOLDEN Ads Feed – App-side contract (0.7.4)

The Android player now requests active promotional banners from the existing GOLDEN Host Manager API:

`GET https://goldenrq.xyz/golden-host-manager/api/index.php?route=ads`

The endpoint is intentionally public/read-only for player clients. The Host Manager panel implementation is a separate follow-up task.

Expected JSON response:

```json
{
  "success": true,
  "ads": [
    {
      "id": 1,
      "image_url": "https://cdn.example.com/golden/ad-01.webp",
      "title": "عنوان الإعلان",
      "description": "وصف اختياري",
      "target_url": "https://example.com/offer",
      "duration_seconds": 5,
      "enabled": true,
      "sort_order": 1
    }
  ]
}
```

Rules:
- The player accepts at most 10 active entries.
- `image_url` must be an HTTPS direct image URL.
- `target_url` is optional and is opened only when it is a valid HTTPS URL.
- `duration_seconds` is clamped to 3–15 seconds (default 5).
- Entries with `enabled: false` are ignored.
- The feed is refreshed every 15 minutes.
- Rotation pauses while the banner has Android TV remote focus.
- If the endpoint is unavailable or returns no valid ads, the existing media-feature carousel remains visible.
- The panel must validate URLs, serve HTTPS, and return JSON with the schema above.
