package com.goldeniptv.player.notifications;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

/** One instance per live channel. All state transitions run on the player thread. */
public final class LiveRoute {
    private static final String PILOT = "96a061a69a9b855ce60652770adf12453e3c5c22b78e801f7294bb65e5292ef3";
    public static boolean pilot(boolean debug, String installation) {
        if (!debug || installation == null) return false;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(installation.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format(Locale.ROOT,"%02x",b & 255));
            return PILOT.equals(hex.toString());
        } catch (Exception ignored) { return false; }
    }

    private boolean retried, switched, pending, restored;
    public boolean retry() {
        if (retried || switched) return false;
        retried = true;
        return true;
    }
    public boolean begin() {
        if (switched) return false;
        switched = pending = true;
        return true;
    }
    public boolean proof() {
        if (!switched) retried = false;
        boolean notify = pending;
        pending = false;
        return notify;
    }
    public boolean restore() {
        if (!switched || restored) return false;
        pending = false;
        restored = true;
        return true;
    }
    public boolean waiting() { return pending; }

    /** Require the same id and exact HTTPS base from both protected routing and package resolution. */
    public static String target(boolean authorized, int current, int selected, int resolved,
                                String panelBase, String packageBase, String source, String stream) {
        if (!authorized || current <= 0 || selected <= 0 || current == selected || selected != resolved) return null;
        try {
            String dest = panelBase.replaceAll("/+$","");
            String origin = source.replaceAll("/+$","");
            if (!dest.equals(packageBase.replaceAll("/+$","")) || dest.equalsIgnoreCase(origin)) return null;
            URI base = URI.create(dest);
            if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost()==null ||
                base.getRawUserInfo()!=null || base.getRawQuery()!=null || base.getRawFragment()!=null ||
                base.getPort()==0 || base.getPort()>65535 || !base.normalize().equals(base)) return null;
            if (!stream.startsWith(origin + "/live/")) return null;
            String tail = stream.substring(origin.length());
            if (!tail.matches("/live/[^/?#]+/[^/?#]+/[^/?#]+")) return null;
            URI result = URI.create(dest + tail);
            if (!result.normalize().equals(result)) return null;
            return result.toASCIIString();
        } catch (RuntimeException ignored) { return null; }
    }
}
