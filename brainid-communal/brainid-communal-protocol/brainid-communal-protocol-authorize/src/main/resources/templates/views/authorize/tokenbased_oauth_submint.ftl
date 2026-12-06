<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in to application</title>
</head>
<body>
<form id="tokenbased-oauth" method="post" action="${action}">
    <input type="hidden" name="token" value="${token}">
    <noscript>
        <button type="submit">Continue</button>
    </noscript>
</form>
<script>document.getElementById("tokenbased-oauth").submit();</script>
</body>
</html>
