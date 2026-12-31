package com.amigos.android.medios;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;

public class ServerAddressTest {
    @Test
    public void addsWhatIsMissing() {
        assertEquals(Arrays.asList("http://192.168.1.5:8096", "https://192.168.1.5"),
                ServerAddress.getCandidates(" 192.168.1.5 "));
        assertEquals(Arrays.asList("http://nas:9000", "https://nas:9000"),
                ServerAddress.getCandidates("nas:9000/"));
        assertEquals(Arrays.asList("http://nas", "http://nas:8096"),
                ServerAddress.getCandidates("http://nas"));
    }

    @Test
    public void keepsCompleteAddresses() {
        assertEquals(Collections.singletonList("https://music.example.com/emby"),
                ServerAddress.getCandidates("https://music.example.com/emby/"));
        assertEquals(Collections.singletonList("http://10.0.0.2:8096"),
                ServerAddress.getCandidates("http://10.0.0.2:8096/web/index.html#!/home"));
        assertEquals(Collections.emptyList(), ServerAddress.getCandidates("  "));
    }

    @Test
    public void recognizesHomeNetwork() throws Exception {
        for (String local : new String[] {"192.168.1.5", "10.0.2.2", "172.16.0.1", "127.0.0.1",
                "169.254.1.1", "100.100.1.1", "fd12:3456::1", "fe80::1", "::1"}) {
            assertTrue(local, ServerAddress.isLocal(InetAddress.getByName(local)));
        }
        for (String remote : new String[] {"8.8.8.8", "172.32.0.1", "192.169.1.1", "100.128.0.1",
                "2001:4860:4860::8888"}) {
            assertFalse(remote, ServerAddress.isLocal(InetAddress.getByName(remote)));
        }
    }

    @Test
    public void needsHttpsOnInternet() throws Exception {
        assertThrows(ServerAddress.InsecureException.class,
                () -> ServerAddress.checkSecure("http://8.8.8.8:8096"));
        ServerAddress.checkSecure("https://8.8.8.8:8096");
        ServerAddress.checkSecure("http://192.168.1.5:8096");
    }
}
