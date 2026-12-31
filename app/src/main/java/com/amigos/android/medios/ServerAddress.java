package com.amigos.android.medios;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Works out how to reach a music server, and whether that is safe. */
final class ServerAddress {
    private static final String DEFAULT_PORT = ":8096";

    /** Thrown for a server on the internet without https, as others could see the password. */
    static class InsecureException extends IOException {}

    private ServerAddress() {}

    /** Returns the addresses that someone could mean, such as by "192.168.1.5", likeliest first. */
    static List<String> getCandidates(String typed) {
        // People may copy the address from their browser, which ends in something like /web/index.html
        String address = typed.trim().replaceFirst("/web(/.*)?$", "").replaceFirst("/+$", "");
        if (address.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> candidates = new ArrayList<>();
        String lowerCase = address.toLowerCase(Locale.ROOT);
        boolean hasPort = address.matches("(?i)(https?://)?[^/]*:\\d+(/.*)?");
        if (lowerCase.startsWith("https://")) {
            candidates.add(address);
        } else if (lowerCase.startsWith("http://")) {
            candidates.add(address);
            if (!hasPort) {
                candidates.add(address + DEFAULT_PORT);
            }
        } else {
            candidates.add("http://" + address + (hasPort ? "" : DEFAULT_PORT));
            candidates.add("https://" + address);
        }
        return candidates;
    }

    /** Only allows servers without https on the home network. Looks up the address, so it's slow. */
    static void checkSecure(String url) throws IOException {
        URL parsed = new URL(url);
        if (parsed.getProtocol().equals("https")) {
            return;
        }
        for (InetAddress address : InetAddress.getAllByName(parsed.getHost())) {
            if (!isLocal(address)) {
                throw new InsecureException();
            }
        }
    }

    /** Whether this address can only be on the same network as the phone, or on a VPN. */
    static boolean isLocal(InetAddress address) {
        byte[] bytes = address.getAddress();
        // Private IPv6 networks: fc00::/7
        boolean isPrivateV6 = bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc;
        // Used by VPNs such as Tailscale: 100.64.0.0/10
        boolean isVpn = bytes.length == 4 && bytes[0] == 100 && (bytes[1] & 0xc0) == 64;
        return address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || isPrivateV6 || isVpn;
    }
}
