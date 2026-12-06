<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Protected application sign-in</title>
</head>
<body>
<main>
    <h1>Protected application</h1>
    <p>Enter the application login password to continue.</p>
    <#if error??>
    <p class="error">${error}</p>
    </#if>
    <form id="protected-forward" method="post" action="${action}">
        <input type="hidden" name="redirect_uri" value="${redirect_uri!''}">
        <input type="hidden" name="appId" value="${appId!''}">
        <label>
            Password
            <input type="password" name="password" autocomplete="current-password" required>
        </label>
        <button type="submit">Continue</button>
    </form>
</main>
</body>
</html>
