package cn.tolim.brainid.communal.web;

import cn.tolim.brainid.communal.web.cors.CorsProbeController;
import cn.tolim.brainid.communal.web.error.ErrorProbeController;
import cn.tolim.brainid.communal.web.i18n.LocalizedProbeController;
import cn.tolim.brainid.communal.web.json.ApiJsonProbeController;
import cn.tolim.brainid.communal.web.pagination.PagingProbeController;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackageClasses = {ErrorProbeController.class, PagingProbeController.class,
        CorsProbeController.class, ApiJsonProbeController.class, LocalizedProbeController.class})
class TestApplication {
}