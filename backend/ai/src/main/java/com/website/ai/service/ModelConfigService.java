package com.website.ai.service;

import com.website.ai.dto.ModelConfigRequest;
import com.website.ai.dto.ModelConfigVO;
import com.website.ai.dto.ModelCredential;
import com.website.ai.entity.AiModelConfig;
import com.website.ai.repository.AiModelConfigRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import com.website.common.util.AesUtil;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 模型配置服务：API Key 加密存储、脱敏展示、服务端解密调用。
 */
@Service
public class ModelConfigService {

    private static final Map<String, String> PROVIDER_BASE_URLS = Map.of(
            "deepseek", "https://api.deepseek.com",
            "kimi", "https://api.moonshot.cn/v1",
            "glm", "https://open.bigmodel.cn/api/paas/v4"
    );
    private static final Set<String> KNOWN_PROVIDERS = Set.of("deepseek", "kimi", "glm", "custom");

    private final AiModelConfigRepository repository;
    private final AesUtil aesUtil;

    public ModelConfigService(AiModelConfigRepository repository, AesUtil aesUtil) {
        this.repository = repository;
        this.aesUtil = aesUtil;
    }

    public List<ModelConfigVO> list(Long userId) {
        return repository.findByUserIdOrderByIdAsc(userId).stream().map(this::toVO).toList();
    }

    public ModelConfigVO create(Long userId, ModelConfigRequest req) {
        validate(req, true);
        AiModelConfig c = new AiModelConfig();
        c.setUserId(userId);
        c.setProvider(normProvider(req));
        c.setModelName(req.modelName().trim());
        c.setApiKey(aesUtil.encrypt(req.apiKey().trim()));
        c.setBaseUrl(resolveBaseUrl(req));
        c.setEnabled(true);
        repository.save(c);
        return toVO(c);
    }

    public ModelConfigVO update(Long userId, Long id, ModelConfigRequest req) {
        AiModelConfig c = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        validate(req, false);
        c.setProvider(normProvider(req));
        c.setModelName(req.modelName().trim());
        if (req.apiKey() != null && !req.apiKey().isBlank()) {
            c.setApiKey(aesUtil.encrypt(req.apiKey().trim()));
        }
        c.setBaseUrl(resolveBaseUrl(req));
        repository.save(c);
        return toVO(c);
    }

    public void delete(Long userId, Long id) {
        AiModelConfig c = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        repository.delete(c);
    }

    /** 供聊天/生成文件内部使用：解密后的凭据 */
    public ModelCredential resolve(Long userId, Long id) {
        AiModelConfig c = repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        if (!c.isEnabled()) {
            throw new BizException(ResultCode.RESOURCE_NOT_FOUND.getCode(), "模型配置已禁用");
        }
        return new ModelCredential(c.getModelName(), c.getBaseUrl(), aesUtil.decrypt(c.getApiKey()));
    }

    /** 该用户的第一个可用模型配置；一个都没有时返回 null，由调用方决定如何降级 */
    public ModelCredential resolveFirstEnabled(Long userId) {
        return repository.findByUserIdOrderByIdAsc(userId).stream()
                .filter(AiModelConfig::isEnabled)
                .findFirst()
                .map(c -> new ModelCredential(c.getModelName(), c.getBaseUrl(), aesUtil.decrypt(c.getApiKey())))
                .orElse(null);
    }

    private String normProvider(ModelConfigRequest req) {
        return req.provider().trim().toLowerCase();
    }

    private void validate(ModelConfigRequest req, boolean requireKey) {
        String provider = req.provider() == null ? "" : normProvider(req);
        if (!KNOWN_PROVIDERS.contains(provider)) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "不支持的模型服务商");
        }
        if (requireKey && (req.apiKey() == null || req.apiKey().isBlank())) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "API Key 不能为空");
        }
        if ("custom".equals(provider) && (req.baseUrl() == null || req.baseUrl().isBlank())) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "自定义服务商需填写 Base URL");
        }
    }

    private String resolveBaseUrl(ModelConfigRequest req) {
        if (req.baseUrl() != null && !req.baseUrl().isBlank()) {
            return req.baseUrl().trim();
        }
        return PROVIDER_BASE_URLS.getOrDefault(normProvider(req), "");
    }

    private ModelConfigVO toVO(AiModelConfig c) {
        String plain = aesUtil.decrypt(c.getApiKey());
        return new ModelConfigVO(c.getId(), c.getProvider(), c.getModelName(), mask(plain), c.getBaseUrl(), c.isEnabled());
    }

    /** 前端脱敏展示：sk-****abcd */
    private String mask(String key) {
        if (key == null || key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 3) + "****" + key.substring(key.length() - 4);
    }
}
