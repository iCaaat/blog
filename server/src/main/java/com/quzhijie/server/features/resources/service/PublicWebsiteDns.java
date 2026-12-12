package com.quzhijie.server.features.resources.service;

import org.apache.hc.client5.http.DnsResolver;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

final class PublicWebsiteDns implements DnsResolver {
    @Override
    public InetAddress[] resolve(String host) throws UnknownHostException {
        var addresses = InetAddress.getAllByName(host);
        if (Arrays.stream(addresses).anyMatch(address -> !isPublic(address))) {
            throw new UnknownHostException("Website address is outside the public Internet");
        }
        return addresses;
    }

    @Override
    public String resolveCanonicalHostname(String host) {
        return host;
    }

    static boolean isPublic(InetAddress address) {
        byte[] bytes = address.getAddress();
        int first = Byte.toUnsignedInt(bytes[0]);
        int second = Byte.toUnsignedInt(bytes[1]);
        int third = Byte.toUnsignedInt(bytes[2]);
        if (bytes.length == 16) {
            // Permit global unicast, excluding special-use, documentation and transition prefixes.
            return (first & 0xe0) == 0x20
                    && !(first == 0x20 && second == 0x01 && (third < 2 || third == 0x0d && bytes[3] == (byte) 0xb8))
                    && !(first == 0x20 && second == 0x02)
                    && !(first == 0x3f && second == 0xff && third < 16);
        }
        return first != 0 && first != 10 && first != 127 && first < 224
                && !(first == 100 && second >= 64 && second <= 127)
                && !(first == 169 && second == 254)
                && !(first == 172 && second >= 16 && second <= 31)
                && !(first == 192 && (second == 168 || second == 0 && (third == 0 || third == 2)
                        || second == 88 && third == 99))
                && !(first == 198 && (second == 18 || second == 19 || second == 51 && third == 100))
                && !(first == 203 && second == 0 && third == 113);
    }
}
