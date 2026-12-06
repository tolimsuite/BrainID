<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Redirecting</title>
    <#if redirect_uri?? && redirect_uri?has_content>
        <meta http-equiv="refresh" content="0;url=${redirect_uri}">
    </#if>
</head>
<body>
<main>
    <#if errorMessage?? && errorMessage?has_content>
        <p>${errorMessage}</p>
    </#if>
    <#if redirect_uri?? && redirect_uri?has_content>
        <p><a href="${redirect_uri}">Continue</a></p>
    <#else>
        <p>No redirect target was provided.</p>
    </#if>
</main>
</body>
</html>
