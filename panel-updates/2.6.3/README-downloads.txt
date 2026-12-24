WAJED PANEL - Public downloads (2.6.3)
1. Back up the panel files and SQLite database. Extract this ZIP contents into
   C:\inetpub\wwwroot\golden-host-manager (or the Linux panel root).
   Keep existing storage, database, keys, and app-update authorisation unchanged.
2. Under Updates, upload and test an APK, then activate it. Prefer the signed
   production package com.wajedplay.player. Debug package is for tests only.
3. Open Downloads management (downloads.php), choose the correct package,
   confirm the active release is intended for public distribution, then enable.
   Public downloading is OFF until explicitly enabled.
4. Public page: https://goldenrq.xyz/golden-host-manager/download.php
   Direct file: https://goldenrq.xyz/golden-host-manager/get-apk.php
   QR is rendered locally for the fixed public page; it does not contact an external QR service.
5. After deployment, submit the direct APK URL at https://go.aftvnews.com/
   and enter the returned Downloader code in downloads.php. No code is pre-generated.
6. Activating a newer release for the selected package changes the public download.
   Drafts and disabled releases are not published. Stop public downloads at any time.
   Android requires same package and signing certificate for in-place upgrades.
7. Download counts are request starts, not completed installs or unique clients.
   Range request continuation is supported. Public downloads are streamed from the
   existing protected storage through the PHP endpoint; never expose storage directly.
8. Cloudflare/CDN is not enabled by this patch. Keep download.php and get-apk.php
   uncached to avoid stale downloads after an update or stop. If using a CDN later,
   use immutable, separately versioned releases and a revocation-aware configuration.
No APK changes or activation database replacement. No public activation endpoint.
