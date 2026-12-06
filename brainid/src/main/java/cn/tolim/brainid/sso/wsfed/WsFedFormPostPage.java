package cn.tolim.brainid.sso.wsfed;

import org.springframework.web.util.HtmlUtils;

public final class WsFedFormPostPage {

    private WsFedFormPostPage() {
    }

    public static String render(WsFedOutcome.FormPost form) {
        StringBuilder page = new StringBuilder(512)
                .append("<!DOCTYPE html>\n<html lang=\"en\">\n<head><meta charset=\"UTF-8\">")
                .append("<title>Signing in</title></head>\n<body>\n")
                .append("<form id=\"wsfed-post-binding\" method=\"post\" action=\"")
                .append(HtmlUtils.htmlEscape(form.action())).append("\">\n")
                .append("<input type=\"hidden\" name=\"wresult\" value=\"")
                .append(HtmlUtils.htmlEscape(form.wresult())).append("\">\n");
        if (form.context() != null) {
            page.append("<input type=\"hidden\" name=\"wctx\" value=\"")
                    .append(HtmlUtils.htmlEscape(form.context())).append("\">\n");
        }
        return page.append("<noscript><button type=\"submit\">Continue</button></noscript>\n")
                .append("</form>\n")
                .append("<script>document.getElementById(\"wsfed-post-binding\").submit();")
                .append("</script>\n")
                .append("</body>\n</html>\n")
                .toString();
    }
}