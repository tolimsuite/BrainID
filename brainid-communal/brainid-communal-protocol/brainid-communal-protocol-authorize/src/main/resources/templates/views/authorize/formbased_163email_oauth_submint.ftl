<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in to application</title>
</head>
<body>
<form id="formbased-email" method="post" action="${action}">
    <#if usernameMapping?? && usernameMapping?has_content>
        <input type="hidden" name="${usernameMapping}" value="${email}">
    <#else>
        <input type="hidden" name="email" value="${email}">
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
<script>document.getElementById("formbased-email").submit();</script>
</body>
</html>
