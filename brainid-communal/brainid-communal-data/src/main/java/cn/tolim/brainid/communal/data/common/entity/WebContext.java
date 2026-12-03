package cn.tolim.brainid.communal.data.common.entity;

import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import cn.tolim.brainid.communal.core.util.date.DateUtils;
import cn.tolim.brainid.communal.data.organization.entity.Institutions;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.apache.commons.logging.LogFactory;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.NoSuchMessageException;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.security.web.util.UrlUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

import java.util.*;

public final class WebContext {
    public static final String ipAddressRegex = "\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}";
    static final Logger _logger = LoggerFactory.getLogger(WebContext.class);
    public static StandardEnvironment properties;
    public static ApplicationContext applicationContext;
    public static ArrayList<String> sessionAttributeNameList = new ArrayList<String>();

    public static ArrayList<String> logoutAttributeNameList = new ArrayList<String>();

    public static IdGeneratorFactory idGeneratorFactory;

    static {
        sessionAttributeNameList.add(WebConstants.AUTHENTICATION);

        sessionAttributeNameList.add(WebConstants.AUTHORIZE_SIGN_ON_APP);
        sessionAttributeNameList.add(WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER);

        sessionAttributeNameList.add(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE);

        sessionAttributeNameList.add(WebConstants.CURRENT_INST);

        sessionAttributeNameList.add(WebConstants.FIRST_SAVED_REQUEST_PARAMETER);

        logoutAttributeNameList.add(WebConstants.AUTHENTICATION);

        logoutAttributeNameList.add(WebConstants.AUTHORIZE_SIGN_ON_APP);
        logoutAttributeNameList.add(WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER);

        logoutAttributeNameList.add(WebConstants.CURRENT_USER_PASSWORD_SET_TYPE);


        logoutAttributeNameList.add(WebConstants.FIRST_SAVED_REQUEST_PARAMETER);

    }

    public static void init(ApplicationContext context) {
        applicationContext = context;
    }

    public static void initProperties(StandardEnvironment standardEnvironment) {
        properties = standardEnvironment;
    }

    public static void clearMessage() {
        removeAttribute(WebConstants.CURRENT_MESSAGE);
    }


    public static ApplicationContext getApplicationContext() {
        return WebApplicationContextUtils.getWebApplicationContext(getSession().getServletContext());
    }

    public static Object getBean(String name) {
        if (applicationContext == null) {
            return getApplicationContext().getBean(name);
        } else {
            return applicationContext.getBean(name);
        }
    }

    public static <T> T getBean(String name, Class<T> requiredType) throws BeansException {
        if (applicationContext == null) {
            return getApplicationContext().getBean(name, requiredType);
        } else {
            return applicationContext.getBean(name, requiredType);
        }
    }

    public static String getProperty(String key) {
        return properties.getProperty(key);
    }

    public static String getServerPort() {
        return getProperty("server.port");
    }

    public static HttpServletRequest getRequest() {
        return ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
    }

    public static HttpServletResponse getResponse() {
        return ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getResponse();
    }

    public static String getContextPath(boolean isContextPath) {
        HttpServletRequest httpServletRequest = WebContext.getRequest();
        return getContextPath(httpServletRequest, isContextPath);
    }

    public static String getContextPath(HttpServletRequest request, boolean isContextPath) {
        String fullRequestUrl = UrlUtils.buildFullRequestUrl(request);
        StringBuilder url = new StringBuilder(fullRequestUrl.substring(0, fullRequestUrl.indexOf(request.getContextPath())));

        if (isContextPath) {
            url.append(request.getContextPath());
        }

        _logger.trace("http ContextPath {}", url);
        return url.toString();
    }

    public static void printRequest(final HttpServletRequest request) {
        _logger.info("getContextPath : {}", request.getContextPath());
        _logger.info("getRequestURL : {} ", request.getRequestURL());
        _logger.info("URL : {}", request.getRequestURI().substring(request.getContextPath().length()));
        _logger.info("getMethod : {} ", request.getMethod());
        _logger.info("Request IpAddress : {} ", getRequestIpAddress(request));

        Enumeration<String> headerNames = request.getHeaderNames();
        while (headerNames.hasMoreElements()) {
            String key = headerNames.nextElement();
            String value = request.getHeader(key);
            _logger.info("Header key {} , value {}", key, value);
        }

        Enumeration<String> parameterNames = request.getParameterNames();
        while (parameterNames.hasMoreElements()) {
            String key = parameterNames.nextElement();
            String value = request.getParameter(key);
            _logger.info("Parameter {} , value {}", key, value);
        }
    }

    public static HttpSession getSession() {
        return getRequest().getSession();
    }

    public static HttpSession getSession(boolean create) {
        _logger.info("new Session created");
        return getRequest().getSession(create);
    }

    public static void setAttribute(String name, Object value) {
        getSession().setAttribute(name, value);
    }

    public static Object getAttribute(String name) {
        return getSession().getAttribute(name);
    }

    public static void removeAttribute(String name) {
        getSession().removeAttribute(name);
    }

    public static String getParameter(String name) {
        return getRequest().getParameter(name);
    }

    public static Institutions getInst() {
        return (Institutions) getAttribute(WebConstants.CURRENT_INST);
    }

    public static String encoding(String encodingString) {
        ApplicationConfig applicationConfig = getBean("applicationConfig", ApplicationConfig.class);
        return applicationConfig.getCharacterEncodingConfig().encoding(encodingString);
    }

    public static Locale getLocale() {
        return RequestContextUtils.getLocale(getRequest());
    }

    public static Map<String, String> getRequestParameterMap(HttpServletRequest request) {
        Map<String, String> map = new HashMap<>();
        Map<String, String[]> parameters = request.getParameterMap();
        for (String key : parameters.keySet()) {
            String[] values = parameters.get(key);
            map.put(key, values != null && values.length > 0 ? values[0] : null);
        }
        return map;
    }

    public static Cookie getCookie(HttpServletRequest request, String name) {
        Map<String, Cookie> cookieMap = getCookieAll(request);
        if (cookieMap.containsKey(name)) {
            return cookieMap.get(name);
        } else {
            return null;
        }
    }

    private static Map<String, Cookie> getCookieAll(HttpServletRequest request) {
        Map<String, Cookie> cookieMap = new HashMap<>();
        Cookie[] cookies = request.getCookies();
        if (null != cookies) {
            for (Cookie cookie : cookies) {
                cookieMap.put(cookie.getName(), cookie);
            }
        }
        return cookieMap;
    }

    public static HttpServletResponse setCookie(
            HttpServletResponse response, String domain, String name, String value, int time) {
        Cookie cookie = new Cookie(name, value);
        cookie.setPath("/");
        if (domain != null) {
            cookie.setDomain(domain);
        }
        if (time >= 0) {
            cookie.setMaxAge(time);
        }
        response.addCookie(cookie);
        return response;
    }

    public static HttpServletResponse expiryCookie(
            HttpServletResponse response, String domain, String name, String value) {
        WebContext.setCookie(response, domain, name, value, 0);
        return response;
    }

    public static HttpServletResponse setCookie(
            HttpServletResponse response, String domain, String name, String value) {
        WebContext.setCookie(response, domain, name, value, -1);
        return response;
    }

    public static String getCurrentDate() {
        return DateUtils.getCurrentDateAsString(DateUtils.FORMAT_DATE_YYYY_MM_DD);
    }

    public static String getSystemNavRootId() {
        return "100000000000";
    }

    public static final String getRequestIpAddress() {
        return getRequestIpAddress(getRequest());
    }

    public static final String getRequestIpAddress(HttpServletRequest request) {
        String ipAddress = request.getHeader("x-forwarded-for");
        if (ipAddress == null || ipAddress.length() == 0 || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("Proxy-Client-IP");
        }
        if (ipAddress == null || ipAddress.length() == 0 || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ipAddress == null || ipAddress.length() == 0 || "unknown".equalsIgnoreCase(ipAddress)) {
            ipAddress = request.getRemoteAddr();
        }
        LogFactory.getLog(WebContext.class).trace(
                "getRequestIpAddress() RequestIpAddress:" + ipAddress);
        return ipAddress;
    }

    public static boolean captchaValid(String captcha) {
        return (captcha != null &&
                captcha.equals(WebContext.getSession().getAttribute(
                        WebConstants.KAPTCHA_SESSION_KEY).toString()));
    }

    public static String getI18nValue(String code) {
        try {
            return getApplicationContext().getMessage(
                    code.toString(),
                    null,
                    getLocale());
        } catch (NoSuchMessageException e) {
            _logger.error("Failed to resolve i18n message for code {}", code, e);
            throw new IllegalStateException("Failed to resolve i18n message for code " + code, e);
        }
    }

    public static String getI18nValue(String code, Object[] filedValues) {
        try {
            return getApplicationContext().getMessage(
                    code,
                    filedValues,
                    getLocale());
        } catch (NoSuchMessageException e) {
            _logger.error("Failed to resolve i18n message for code {}", code, e);
            throw new IllegalStateException("Failed to resolve i18n message for code " + code, e);
        }
    }

    public static String getRequestLocale() {
        return "";
    }

    public static String genId() {
        if (idGeneratorFactory == null) {
            idGeneratorFactory = new IdGeneratorFactory();
        }
        return idGeneratorFactory.generate();
    }

    public static void setIdGeneratorFactory(IdGeneratorFactory idGeneratorFactory) {
        WebContext.idGeneratorFactory = idGeneratorFactory;
    }

    public static ModelAndView redirect(String redirectUrl) {
        return new ModelAndView("redirect:" + redirectUrl);
    }

    public static ModelAndView forward(String forwardUrl) {
        return new ModelAndView("forward:" + forwardUrl);
    }

    public static boolean compare(String databaseProduct) {
        return databaseProduct.equalsIgnoreCase(ApplicationConfig.getDatabaseProduct());
    }

    public static String version() {
        StringBuffer version = new StringBuffer();
        version.append("-----------------------------------------------------------");
        version.append("+                      BrainID Community  Edition  ");
        version.append("+                      Single   Sign   On ( SSO ) ");
        version.append("+                           Version %s".formatted(
                WebContext.properties.getProperty("application.formatted-version")));
        version.append("+");
        version.append("+                 {}Copyright 2018 - {} https://www.tolim.cn/",
                (char) 0xA9, new DateTime().getYear()
        );
        version.append("+                 .         All rights reserved         . ");
        version.append("-----------------------------------------------------------");
        return version.toString();
    }
}
