package cn.tolim.brainid.support.autoconfiguration;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@AutoConfiguration
@EnableConfigurationProperties(SupportProperties.class)
public class SupportAutoConfiguration {}
