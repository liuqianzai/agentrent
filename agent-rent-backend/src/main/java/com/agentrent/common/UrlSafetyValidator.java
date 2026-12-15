package com.agentrent.common;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;

/**
 * 外部智能体代理地址 SSRF 安全校验器
 */
@Component
public class UrlSafetyValidator {

    public void validateExternalUrl(String rawUrl) {
        if (!StringUtils.hasText(rawUrl)) {
            return;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.startsWith("mock://")) {
            return;
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (Exception ex) {
            throw new BusinessException("外部接口地址格式无效");
        }

        String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new BusinessException("外部接口仅支持 http、https 或 mock:// 协议");
        }
        String host = uri.getHost();
        if (!StringUtils.hasText(host)) {
            throw new BusinessException("外部接口地址缺少有效域名或 IP");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost) || lowerHost.endsWith(".local") || lowerHost.endsWith(".internal")) {
            throw new BusinessException("外部接口地址不允许指向内网或本地地址");
        }

        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses.length == 0) {
                throw new BusinessException("无法解析外部接口域名");
            }
            for (InetAddress addr : addresses) {
                if (isBlockedAddress(addr)) {
                    throw new BusinessException("外部接口地址不允许指向内网或本地地址");
                }
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException("无法解析外部接口地址：" + host);
        }
    }

    public boolean isBlockedAddress(InetAddress addr) {
        if (addr == null) {
            return true;
        }
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (addr instanceof Inet4Address && bytes.length == 4) {
            int first = bytes[0] & 0xFF;
            int second = bytes[1] & 0xFF;
            if (first == 0) {
                return true;
            }
            if (first == 100 && second >= 64 && second <= 127) {
                return true;
            }
        }
        if (addr instanceof Inet6Address && bytes.length == 16) {
            int first = bytes[0] & 0xFF;
            if ((first & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }
}
