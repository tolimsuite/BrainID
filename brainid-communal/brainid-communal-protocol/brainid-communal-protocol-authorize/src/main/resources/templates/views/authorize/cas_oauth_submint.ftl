<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>CAS sign-in</title>
    <#if callbackUrl?? && callbackUrl?has_content>
        <meta http-equiv="refresh" content="0;url=${callbackUrl}">
    </#if>
</head>
<body>
<main>
    <#if errorMessage?? && errorMessage?has_content>
        <h1>CAS service is not registered</h1>
        <p>The requested service is not available.</p>
    <#elseif callbackUrl?? && callbackUrl?has_content>
        <p>Continue to the application.</p>
        <p><a href="${callbackUrl}">Continue</a></p>
    <#else>
        <h1>CAS sign-in could not be completed</h1>
    </#if>
</main>
</body>
</html>
