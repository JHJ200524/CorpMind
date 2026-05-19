package org.nageoffer.corpmind.gray.support;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import org.nageoffer.corpmind.gray.config.GrayProperties;
import org.nageoffer.corpmind.gray.core.GrayContext;
import org.nageoffer.corpmind.gray.core.GrayDecisionService;
import org.springframework.core.env.Environment;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

/**
 * 基于 {@link GrayProperties} 的默认灰度决策：白名单 + 百分比桶。
 */
public class DefaultGrayDecisionService implements GrayDecisionService {

    private final GrayProperties properties;
    private final Environment environment;

    public DefaultGrayDecisionService(GrayProperties properties, Environment environment) {
        this.properties = properties;
        this.environment = environment;
    }

    /** {@inheritDoc} */
    @Override
    public boolean isEnabled(String featureKey, GrayContext context) {
        GrayProperties.FeatureRuleSet ruleSet = properties.getFeatures().get(featureKey);
        if (ruleSet == null || !ruleSet.isEnabled()) {
            return false;
        }
        return matches(ruleSet.getRules(), context);
    }

    /** {@inheritDoc} */
    @Override
    public String resolveGatewayUri(String routeKey, String defaultUri, GrayContext context) {
        GrayProperties.GatewayGrayRouteRule routeRule = properties.getGatewayRoutes().get(routeKey);
        if (routeRule == null || !StringUtils.hasText(routeRule.getGrayUri())) {
            return defaultUri;
        }
        return matches(routeRule.getRules(), context) ? routeRule.getGrayUri() : defaultUri;
    }

    /** 任一规则命中即 true。 */
    private boolean matches(List<GrayProperties.GrayRule> rules, GrayContext context) {
        if (CollectionUtils.isEmpty(rules)) {
            return false;
        }
        return rules.stream().anyMatch(rule -> matchesRule(rule, context));
    }

    /** 单条规则：环境、租户、用户、头与百分比桶。 */
    private boolean matchesRule(GrayProperties.GrayRule rule, GrayContext context) {
        if (!CollectionUtils.isEmpty(rule.getEnvs()) && !rule.getEnvs().contains(resolveEnvironment())) {
            return false;
        }
        if (!CollectionUtils.isEmpty(rule.getDomainIds()) && !rule.getDomainIds().contains(context.domainId())) {
            return false;
        }
        if (!CollectionUtils.isEmpty(rule.getUserIds()) && !rule.getUserIds().contains(context.userId())) {
            return false;
        }
        if (!headersMatch(rule.getHeaders(), context.headers())) {
            return false;
        }
        if (rule.getPercentage() == null) {
            return true;
        }
        return bucket(context.userId() + ":" + context.domainId()) < rule.getPercentage();
    }

    private boolean headersMatch(Map<String, String> expected, Map<String, String> actual) {
        if (CollectionUtils.isEmpty(expected)) {
            return true;
        }
        return expected.entrySet().stream().allMatch(entry -> entry.getValue().equals(actual.get(entry.getKey())));
    }

    /** 对用户+域拼接串做 CRC32 取模 100 的分桶值。 */
    private int bucket(String value) {
        CRC32 crc32 = new CRC32();
        crc32.update((value == null ? "anonymous" : value).getBytes(StandardCharsets.UTF_8));
        return (int) (crc32.getValue() % 100);
    }

    /** 当前 Spring profile，无则 {@code default}。 */
    private String resolveEnvironment() {
        String[] profiles = environment.getActiveProfiles();
        return profiles.length == 0 ? "default" : profiles[0];
    }
}
