package cn.tolim.brainid.communal.gray.config;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import cn.tolim.brainid.communal.gray.domain.GrayMode;

@ConfigurationProperties(prefix = "brainid.gray")
public record GrayProperties(
        @DefaultValue("OFF") GrayMode mode,
        @DefaultValue("0") int percentage,
        @DefaultValue Set<String> allowList) {
}