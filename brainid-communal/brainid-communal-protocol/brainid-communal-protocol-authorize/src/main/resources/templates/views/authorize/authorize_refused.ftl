<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Authorization refused</title>
</head>
<body>
<main>
    <h1>Authorization refused</h1>
    <p>This application authorization request was refused.</p>
    <#if model?? && model.appName??>
        <p>Application: ${model.appName}</p>
    </#if>
</main>
</body>
</html>
