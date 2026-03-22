package com.example.punishments.util;

import java.net.InetAddress;

public final class NetworkUtil {
    private NetworkUtil() {
    }

    public static String toIpString(InetAddress address) {
        return address == null ? null : address.getHostAddress();
    }
}
