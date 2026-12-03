<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>SAML sign-in</title>
</head>
<body>
<form id="saml-post-binding" method="post" action="${action}">
    <input type="hidden" name="SAMLResponse" value="${SAMLResponse}">
    <#if RelayState??>
        <input type="hidden" name="RelayState" value="${RelayState}">
    </#if>
    <noscript>
        <button type="submit">Continue</button>
    </noscript>
</form>
<script>document.getElementById("saml-post-binding").submit();</script>
</body>
</html>
