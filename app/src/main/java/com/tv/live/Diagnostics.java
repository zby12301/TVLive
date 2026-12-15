package com.tv.live;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URL;

/** 对一个直播地址做连通性诊断，结果给用户看 */
public class Diagnostics {

    public static String run(String url) {
        StringBuilder sb = new StringBuilder();
        sb.append("地址：").append(url).append("\n\n");
        String host;
        int port;
        boolean https;
        try {
            URI u = new URI(url);
            host = u.getHost();
            https = "https".equalsIgnoreCase(u.getScheme());
            port = u.getPort() > 0 ? u.getPort() : (https ? 443 : 80);
        } catch (Exception e) {
            return sb.append("地址格式不合法：").append(e.getMessage()).toString();
        }
        if (host == null) return sb.append("地址里没有识别到域名").toString();

        long t0 = System.currentTimeMillis();
        try {
            InetAddress[] addrs = InetAddress.getAllByName(host);
            sb.append("① 域名解析：正常 → ").append(addrs[0].getHostAddress())
                    .append("（").append(System.currentTimeMillis() - t0).append("ms）\n");
        } catch (Exception e) {
            sb.append("① 域名解析：失败 → ").append(e.getClass().getSimpleName()).append("\n");
            sb.append("\n结论：这台电视连 DNS 都解析不了这个域名，通常是网络被限制或 DNS 有问题。");
            return sb.toString();
        }

        t0 = System.currentTimeMillis();
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, port), 8000);
            s.close();
            sb.append("② TCP ").append(host).append(":").append(port).append(" 连接：正常（")
                    .append(System.currentTimeMillis() - t0).append("ms）\n");
        } catch (Exception e) {
            sb.append("② TCP ").append(port).append(" 端口连接：失败 → ")
                    .append(e.getClass().getSimpleName()).append("\n");
            sb.append("\n结论：端口连不上，说明这个域名在你家网络里被封或不可达。");
            return sb.toString();
        }

        t0 = System.currentTimeMillis();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", Net.UA);
            conn.setRequestProperty("Range", "bytes=0-2048");
            int code = conn.getResponseCode();
            String ct = conn.getContentType();
            sb.append("③ HTTP 请求：").append(code).append("（")
                    .append(System.currentTimeMillis() - t0).append("ms）\n");
            sb.append("   Content-Type：").append(ct).append("\n");

            InputStream in = conn.getInputStream();
            byte[] head = new byte[512];
            int n = in.read(head);
            in.close();
            String sample = n > 0 ? new String(head, 0, n, "UTF-8").trim() : "";
            if (sample.startsWith("<!DOCTYPE") || sample.startsWith("<html")
                    || sample.startsWith("<HTML") || sample.startsWith("<?xml")) {
                sb.append("   返回的是网页而不是视频流 → 这个地址可能已失效或被跳转到落地页\n");
            } else if (sample.startsWith("#EXTM3U")) {
                sb.append("   返回内容：HLS 播放列表，格式正确\n");
            } else if (sample.startsWith("#EXT")) {
                sb.append("   返回内容：HLS 分片列表，格式正确\n");
            } else if (n > 0) {
                sb.append("   返回内容开头：").append(sample.length() > 40 ? sample.substring(0, 40) : sample).append("\n");
            }
            if ("https".equalsIgnoreCase(new URI(url).getScheme())) {
                sb.append("\n④ 结论：域名、端口、HTTPS 都通了。若画面仍然黑，多半是解码或这个流本身的问题。\n");
            } else {
                sb.append("\n④ 结论：HTTP 链路正常。\n");
            }
        } catch (javax.net.ssl.SSLException e) {
            sb.append("③ HTTPS 握手：失败 → ").append(e.getClass().getSimpleName()).append("\n");
            sb.append("\n结论：这台电视的证书库太旧，握手被拒了。开启「兼容模式」即可绕过。");
        } catch (Exception e) {
            sb.append("③ HTTP 请求：失败 → ").append(e.getClass().getSimpleName())
                    .append("：").append(e.getMessage()).append("\n");
        } finally {
            if (conn != null) conn.disconnect();
        }
        return sb.toString();
    }
}
