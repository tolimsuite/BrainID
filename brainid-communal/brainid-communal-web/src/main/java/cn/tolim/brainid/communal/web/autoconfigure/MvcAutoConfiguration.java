package cn.tolim.brainid.communal.web.autoconfigure;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.data.organization.service.InstitutionsService;
import cn.tolim.brainid.communal.web.filter.WebInstRequestFilter;
import cn.tolim.brainid.communal.web.filter.WebXssRequestFilter;
import jakarta.servlet.Filter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.endpoint.ApiVersion;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.http.converter.xml.MarshallingHttpMessageConverter;
import org.springframework.oxm.jaxb.Jaxb2Marshaller;
import org.springframework.security.web.servletapi.SecurityContextHolderAwareRequestFilter;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.filter.DelegatingFilterProxy;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;


@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class MvcAutoConfiguration implements WebMvcConfigurer {
    static final Logger _logger = LoggerFactory.getLogger(MvcAutoConfiguration.class);

    @Value("${spring.jackson.date-format:yyyy-MM-dd HH:mm:ss}")
    private String pattern;

    @Bean(name = "messageSource")
    ReloadableResourceBundleMessageSource reloadableResourceBundleMessageSource(
            @Value("${spring.messages.basename:classpath:messages/message}")
            String messagesBasename) {
        _logger.debug("Basename {}", messagesBasename);
        String passwordPolicyMessagesBasename = "classpath:messages/passwordpolicy_message";

        ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        messageSource.setBasenames(messagesBasename, passwordPolicyMessagesBasename);
        messageSource.setUseCodeAsDefaultMessage(false);
        return messageSource;
    }

    @Bean(name = "localeChangeInterceptor")
    LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor localeChangeInterceptor = new LocaleChangeInterceptor();
        localeChangeInterceptor.setParamName("language");
        return localeChangeInterceptor;
    }

    @Bean(name = "handlerMapping")
    RequestMappingHandlerMapping requestMappingHandlerMapping(
            LocaleChangeInterceptor localeChangeInterceptor) {
        RequestMappingHandlerMapping requestMappingHandlerMapping = new RequestMappingHandlerMapping();
        requestMappingHandlerMapping.setInterceptors(localeChangeInterceptor);
        return requestMappingHandlerMapping;
    }

    @Bean(name = "jaxb2Marshaller")
    Jaxb2Marshaller jaxb2Marshaller() {
        Jaxb2Marshaller jaxb2Marshaller = new Jaxb2Marshaller();
        jaxb2Marshaller.setPackagesToScan("cn.tolim.brainid");
        return jaxb2Marshaller;
    }

    @Bean(name = "marshallingHttpMessageConverter")
    MarshallingHttpMessageConverter marshallingHttpMessageConverter(Jaxb2Marshaller jaxb2Marshaller) {
        MarshallingHttpMessageConverter marshallingHttpMessageConverter = new MarshallingHttpMessageConverter();
        marshallingHttpMessageConverter.setMarshaller(jaxb2Marshaller);
        marshallingHttpMessageConverter.setUnmarshaller(jaxb2Marshaller);
        ArrayList<MediaType> mediaTypesList = new ArrayList<>();
        mediaTypesList.add(MediaType.APPLICATION_XML);
        mediaTypesList.add(MediaType.TEXT_XML);
        mediaTypesList.add(MediaType.TEXT_PLAIN);
        _logger.debug("marshallingHttpMessageConverter MediaTypes {}", mediaTypesList);
        marshallingHttpMessageConverter.setSupportedMediaTypes(mediaTypesList);
        return marshallingHttpMessageConverter;
    }

    @Bean(name = "mappingJacksonHttpMessageConverter")
    JacksonJsonHttpMessageConverter jacksonJsonHttpMessageConverter() {
        _logger.debug("ObjectMapper DateFormat {}", pattern);
        JsonMapper mapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                .defaultDateFormat(new SimpleDateFormat(pattern))
                .build();
        JacksonJsonHttpMessageConverter jacksonJsonHttpMessageConverter = new JacksonJsonHttpMessageConverter(mapper);
        ArrayList<MediaType> mediaTypesList = new ArrayList<>();
        mediaTypesList.add(MediaType.APPLICATION_JSON);
        mediaTypesList.add(MediaType.valueOf(ApiVersion.V2.getProducedMimeType().toString()));
        mediaTypesList.add(MediaType.valueOf(ApiVersion.V3.getProducedMimeType().toString()));
        _logger.debug("jacksonJsonHttpMessageConverter MediaTypes {}", mediaTypesList);
        jacksonJsonHttpMessageConverter.setSupportedMediaTypes(mediaTypesList);
        return jacksonJsonHttpMessageConverter;
    }


    @Bean(name = "cookieLocaleResolver")
    LocaleResolver cookieLocaleResolver(
            @Value("${brainid.server.domain:tolim.cn}")
            String domainName
    ) {
        _logger.debug("DomainName {}", domainName);
        CookieLocaleResolver cookieLocaleResolver = new CookieLocaleResolver("brainid_locale");
        cookieLocaleResolver.setCookieDomain(domainName);
        cookieLocaleResolver.setCookieMaxAge(Duration.ofDays(14));
        return cookieLocaleResolver;
    }

    @Bean
    StringHttpMessageConverter stringHttpMessageConverter() {
        return new StringHttpMessageConverter();
    }

    @Bean(name = "addConverterRequestMappingHandlerAdapter")
    RequestMappingHandlerAdapter requestMappingHandlerAdapter(
            JacksonJsonHttpMessageConverter jacksonJsonHttpMessageConverter,
            MarshallingHttpMessageConverter marshallingHttpMessageConverter,
            StringHttpMessageConverter stringHttpMessageConverter,
            RequestMappingHandlerAdapter requestMappingHandlerAdapter) {
        List<HttpMessageConverter<?>> httpMessageConverterList = new ArrayList<>();
        // ByteArray is required so springdoc-openapi does not render binary responses as Base64.
        httpMessageConverterList.add(new ByteArrayHttpMessageConverter());
        httpMessageConverterList.add(stringHttpMessageConverter);
        httpMessageConverterList.add(jacksonJsonHttpMessageConverter);
        httpMessageConverterList.add(marshallingHttpMessageConverter);
        _logger.debug("stringHttpMessageConverter {}", stringHttpMessageConverter.getDefaultCharset());

        requestMappingHandlerAdapter.setMessageConverters(httpMessageConverterList);
        return requestMappingHandlerAdapter;
    }

    @Bean(name = "restTemplate")
    RestTemplate restTemplate(
            JacksonJsonHttpMessageConverter jacksonJsonHttpMessageConverter,
            MarshallingHttpMessageConverter marshallingHttpMessageConverter) {
        RestTemplate restTemplate = new RestTemplate();
        List<HttpMessageConverter<?>> httpMessageConverterList = new ArrayList<>();
        httpMessageConverterList.add(jacksonJsonHttpMessageConverter);
        httpMessageConverterList.add(marshallingHttpMessageConverter);
        restTemplate.setMessageConverters(httpMessageConverterList);
        return restTemplate;
    }


    @Bean
    SecurityContextHolderAwareRequestFilter securityContextHolderAwareRequestFilter() {
        _logger.debug("securityContextHolderAwareRequestFilter init ");
        return new SecurityContextHolderAwareRequestFilter();
    }

    @Bean
    FilterRegistrationBean<Filter> delegatingFilterProxy() {
        _logger.debug("delegatingFilterProxy init for /" + "* ");
        FilterRegistrationBean<Filter> registrationBean = new FilterRegistrationBean<>();
        registrationBean.setFilter(new DelegatingFilterProxy("securityContextHolderAwareRequestFilter"));
        registrationBean.addUrlPatterns("/" + "*");
        registrationBean.setName("delegatingFilterProxy");
        registrationBean.setOrder(2);

        return registrationBean;
    }

    @Bean
    FilterRegistrationBean<Filter> webXssRequestFilter() {
        _logger.debug("webXssRequestFilter init for /" + "* ");
        FilterRegistrationBean<Filter> registrationBean = new FilterRegistrationBean<>(new WebXssRequestFilter());
        registrationBean.addUrlPatterns("/" + "*");
        registrationBean.setName("webXssRequestFilter");
        registrationBean.setOrder(3);
        return registrationBean;
    }

    @Bean
    FilterRegistrationBean<Filter> webInstRequestFilter(
            InstitutionsService institutionsService,
            ApplicationConfig applicationConfig) {
        _logger.debug("WebInstRequestFilter init for /" + "* ");
        FilterRegistrationBean<Filter> registrationBean =
                new FilterRegistrationBean<>(new WebInstRequestFilter(institutionsService, applicationConfig));
        registrationBean.addUrlPatterns("/" + "*");
        registrationBean.setName("webInstRequestFilter");
        registrationBean.setOrder(4);
        return registrationBean;
    }

}
