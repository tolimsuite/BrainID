<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in to application</title>
</head>
<body>
<form id="formbased-redirect-post" method="post" action="${action}">
    <#if usernameMapping?? && usernameMapping?has_content>
        <input type="hidden" name="${usernameMapping}" value="${username}">
    <#else>
        <input type="hidden" name="username" value="${username}">
    </#if>
    <#if passwordMapping?? && passwordMapping?has_content>
        <input type="hidden" name="${passwordMapping}" value="${password}">
    <#else>
        <input type="hidden" name="password" value="${password}">
    </#if>
    <#if isExtendAttr?? && isExtendAttr && extendAttr??>
        <input type="hidden" name="extendAttr" value="${extendAttr}">
    </#if>
    <noscript>
        <button type="submit">Continue</button>
    </noscript>
</form>
<script>document.getElementById("formbased-redirect-post").submit();</script>
</body>
</html>
