package org.nageoffer.corpmind.gray.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "corpmind.gray")
public class GrayProperties {

    private Map<String, FeatureRuleSet> features = new HashMap<>();

    private Map<String, GatewayGrayRouteRule> gatewayRoutes = new HashMap<>();

    public Map<String, FeatureRuleSet> getFeatures() {
        return features;
    }

    public void setFeatures(Map<String, FeatureRuleSet> features) {
        this.features = features;
    }

    public Map<String, GatewayGrayRouteRule> getGatewayRoutes() {
        return gatewayRoutes;
    }

    public void setGatewayRoutes(Map<String, GatewayGrayRouteRule> gatewayRoutes) {
        this.gatewayRoutes = gatewayRoutes;
    }

    public static class FeatureRuleSet {

        private boolean enabled = true;

        private List<GrayRule> rules = new ArrayList<>();

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public List<GrayRule> getRules() {
            return rules;
        }

        public void setRules(List<GrayRule> rules) {
            this.rules = rules;
        }
    }

    public static class GatewayGrayRouteRule {

        private String grayUri;

        private List<GrayRule> rules = new ArrayList<>();

        public String getGrayUri() {
            return grayUri;
        }

        public void setGrayUri(String grayUri) {
            this.grayUri = grayUri;
        }

        public List<GrayRule> getRules() {
            return rules;
        }

        public void setRules(List<GrayRule> rules) {
            this.rules = rules;
        }
    }

    public static class GrayRule {

        private List<String> envs = new ArrayList<>();

        private List<String> domainIds = new ArrayList<>();

        private List<String> userIds = new ArrayList<>();

        private Map<String, String> headers = new HashMap<>();

        private Integer percentage;

        public List<String> getEnvs() {
            return envs;
        }

        public void setEnvs(List<String> envs) {
            this.envs = envs;
        }

        public List<String> getDomainIds() {
            return domainIds;
        }

        public void setDomainIds(List<String> domainIds) {
            this.domainIds = domainIds;
        }

        public List<String> getUserIds() {
            return userIds;
        }

        public void setUserIds(List<String> userIds) {
            this.userIds = userIds;
        }

        public Map<String, String> getHeaders() {
            return headers;
        }

        public void setHeaders(Map<String, String> headers) {
            this.headers = headers;
        }

        public Integer getPercentage() {
            return percentage;
        }

        public void setPercentage(Integer percentage) {
            this.percentage = percentage;
        }
    }
}
