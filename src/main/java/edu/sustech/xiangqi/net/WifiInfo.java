package edu.sustech.xiangqi.net;

import java.io.*;
import java.net.*;
import java.nio.charset.Charset;
import java.util.*;

public class WifiInfo {
    public static final List<String> ALLOWED = Arrays.asList("SUSTech-wifi-5G", "SUSTech-wifi", "SUSTech-802.1x");
    public String ssid;
    public String ip;
    public String interfaceName;

    public static WifiInfo read() {
        WifiInfo info = new WifiInfo();
        try {
            Process process = new ProcessBuilder("netsh", "wlan", "show", "interfaces").redirectErrorStream(true).start();
            String out = new String(process.getInputStream().readAllBytes(), Charset.defaultCharset());
            process.waitFor();
            String current = null;
            for (String line : out.split("\\R")) {
                String s = line.trim();
                if ((s.startsWith("Name") || s.startsWith("名称")) && s.contains(":")) current = s.substring(s.indexOf(':') + 1).trim();
                if (s.startsWith("SSID") && !s.startsWith("BSSID") && s.contains(":")) {
                    String name = s.substring(s.indexOf(':') + 1).trim();
                    if (!name.isEmpty()) { info.ssid = name; info.interfaceName = current; break; }
                }
            }
        } catch (Exception e) {
        }
        info.ip = adapterIp(info.interfaceName);
        if (info.ip == null) info.ip = localIp(info.interfaceName);
        return info;
    }

    public boolean allowed() {
        return ssid != null && ALLOWED.contains(ssid) && ip != null;
    }

    private static String localIp(String preferred) {
        try {
            Enumeration<NetworkInterface> all = NetworkInterface.getNetworkInterfaces();
            List<NetworkInterface> nets = Collections.list(all);
            nets.sort((a, b) -> Boolean.compare(!matches(a, preferred), !matches(b, preferred)));
            for (NetworkInterface net : nets) {
                if (!net.isUp() || net.isLoopback() || net.isVirtual()) continue;
                Enumeration<InetAddress> addresses = net.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress address = addresses.nextElement();
                    if (address instanceof Inet4Address && address.isSiteLocalAddress() && !address.isLoopbackAddress()) return address.getHostAddress();
                }
            }
        } catch (Exception e) {
        }
        return null;
    }

    private static String adapterIp(String name) {
        if (name == null || name.isEmpty()) return null;
        try {
            Process process = new ProcessBuilder("netsh", "interface", "ipv4", "show", "addresses", "name=" + name).redirectErrorStream(true).start();
            String out = new String(process.getInputStream().readAllBytes(), Charset.defaultCharset());
            process.waitFor();
            for (String line : out.split("\\R")) {
                String s = line.trim();
                if (!s.startsWith("IP Address") && !s.startsWith("IP 地址")) continue;
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("([0-9]{1,3}(?:\\.[0-9]{1,3}){3})").matcher(s);
                if (m.find() && !m.group(1).startsWith("0.")) return m.group(1);
            }
        } catch (Exception e) {
        }
        return null;
    }

    private static boolean matches(NetworkInterface net, String preferred) {
        if (preferred != null && (net.getName().equalsIgnoreCase(preferred) || net.getDisplayName().equalsIgnoreCase(preferred) || net.getDisplayName().toLowerCase(Locale.ROOT).contains(preferred.toLowerCase(Locale.ROOT)))) return true;
        return wifiName(net.getName()) || wifiName(net.getDisplayName());
    }

    private static boolean wifiName(String name) {
        String s = name.toLowerCase(Locale.ROOT);
        return s.contains("wi-fi") || s.contains("wifi") || s.contains("wlan") || s.contains("wireless");
    }
}
