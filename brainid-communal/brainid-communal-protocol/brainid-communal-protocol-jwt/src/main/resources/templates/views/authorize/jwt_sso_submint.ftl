<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <title>JWT sign-in</title>
</head>
<body>
<form id="jwt-post-binding" method="post" action="${action}">
    <input type="hidden" name="${jwtName}" value="${token}">
    <input type="hidden" name="tokenType" value="${tokenType}">
    <noscript>
        <button type="submit">Continue</button>
    </noscript>
</form>
<script>document.getElementById("jwt-post-binding").submit();</script>
</body>
</html>
