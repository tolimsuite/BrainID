<!DOCTYPE html>
<html lang="en">
<head>
    <title>Redirect - BrainID</title>
    <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
    <meta name="robots" content="noindex, nofollow, nocache, noarchive"/>
    <meta name="viewport" content="width=device-width,initial-scale=1"/>
</head>
<body>
<noscript>
    <p>
        <strong>Note:</strong> Since your browser does not support JavaScript, you must press the
        Continue button once to proceed.
    </p>
</noscript>
<form action="${acsUrl}" method="post">
    <input type="hidden" name="SAMLResponse" value="${samlResponse}"/>
    <#if relayState?? && relayState?has_content>
        <input type="hidden" name="RelayState" value="${relayState}"/>
    </#if>
    <noscript>
        <button type="submit">Continue</button>
    </noscript>
</form>
<script type="text/javascript" nonce="${nonce}">
    document.forms[0].submit();
</script>
</body>
</html>
