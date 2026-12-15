package com.agentrent.common;

import com.agentrent.admin.service.PlatformConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;

/**
 * 对话输入内容安全关键词过滤组件
 */
@Component
@RequiredArgsConstructor
public class ContentSafetyFilter {

    private final PlatformConfigService platformConfigService;

    public void validateInput(String text) {
        if (!StringUtils.hasText(text)) {
            return;
        }
        String rawKeywords = platformConfigService.getValue("blockedKeywords", "");
        if (containsBlockedWord(text, rawKeywords)) {
            throw new BusinessException(400, "输入内容触发平台安全合规规则，请调整后重试");
        }
    }

    public boolean containsBlockedWord(String text, String rawKeywords) {
        if (!StringUtils.hasText(text) || !StringUtils.hasText(rawKeywords)) {
            return false;
        }
        String lowerText = text.toLowerCase(Locale.ROOT);
        for (String token : rawKeywords.split("[,，\\n]+")) {
            String keyword = token.trim().toLowerCase(Locale.ROOT);
            if (!keyword.isEmpty() && lowerText.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
