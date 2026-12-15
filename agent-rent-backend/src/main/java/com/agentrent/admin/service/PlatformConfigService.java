package com.agentrent.admin.service;

import com.agentrent.admin.entity.PlatformConfig;
import com.agentrent.admin.mapper.PlatformConfigMapper;
import com.agentrent.common.SecretCryptoUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 平台动态配置服务（敏感密钥自动加密与掩码输出）
 */
@Service
@RequiredArgsConstructor
public class PlatformConfigService {

    private static final Set<String> SENSITIVE_KEYS = Set.of("llmApiKey", "embeddingApiKey");

    private final PlatformConfigMapper platformConfigMapper;
    private final SecretCryptoUtil secretCryptoUtil;

    public String getValue(String key, String defaultValue) {
        PlatformConfig cfg = platformConfigMapper.selectById(key);
        if (cfg == null || !StringUtils.hasText(cfg.getConfigValue())) {
            return defaultValue;
        }
        String raw = cfg.getConfigValue().trim();
        return SENSITIVE_KEYS.contains(key) ? secretCryptoUtil.decrypt(raw) : raw;
    }

    public BigDecimal getDecimal(String key, BigDecimal defaultValue) {
        String val = getValue(key, null);
        if (!StringUtils.hasText(val)) {
            return defaultValue;
        }
        try {
            return new BigDecimal(val);
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public Map<String, String> getAllMaskedMap() {
        List<PlatformConfig> list = platformConfigMapper.selectList(null);
        Map<String, String> map = new LinkedHashMap<>();
        for (PlatformConfig item : list) {
            String key = item.getConfigKey();
            String val = item.getConfigValue() != null ? item.getConfigValue() : "";
            map.put(key, SENSITIVE_KEYS.contains(key) ? secretCryptoUtil.mask(val) : val);
        }
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateConfigs(Map<String, String> updates) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue() != null ? entry.getValue().trim() : "";
            if (SENSITIVE_KEYS.contains(key) && secretCryptoUtil.isMasked(val)) {
                continue;
            }
            String storedVal = SENSITIVE_KEYS.contains(key) ? secretCryptoUtil.encrypt(val) : val;

            PlatformConfig existing = platformConfigMapper.selectById(key);
            if (existing != null) {
                existing.setConfigValue(storedVal);
                platformConfigMapper.updateById(existing);
            } else {
                PlatformConfig created = new PlatformConfig();
                created.setConfigKey(key);
                created.setConfigValue(storedVal);
                created.setDescription("");
                platformConfigMapper.insert(created);
            }
        }
    }
}
