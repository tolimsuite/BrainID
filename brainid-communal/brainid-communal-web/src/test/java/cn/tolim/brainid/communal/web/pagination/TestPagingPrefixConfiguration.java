package cn.tolim.brainid.communal.web.pagination;

import cn.tolim.brainid.communal.core.contract.ApiVersion;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@TestConfiguration(proxyBeanMethods = false)
public class TestPagingPrefixConfiguration implements WebMvcConfigurer {

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(
                ApiVersion.PREFIX.substring(0, ApiVersion.PREFIX.length() - 1),
                type -> type == PagingProbeController.class);
    }
}