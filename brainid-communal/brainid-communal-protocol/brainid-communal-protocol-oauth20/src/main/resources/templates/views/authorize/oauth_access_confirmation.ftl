<#ftl output_format="HTML">
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Authorize application</title>
    <script type="text/javascript">
        window.top.location.href = "${model.authorizeApproveUri}?oauth_approval=${model.oauth_approval}&clientId=${model.client.client_id}";
    </script>
</head>
<body>
<main>
    <h1>Authorize ${model.client.client_id}</h1>
    <p>Requested scopes</p>
    <form method="post" action="${model.approvalAction}">
        <input type="hidden" name="oauth_approval" value="${model.oauth_approval}">
        <ul>
            <#list model.scopes as scope, approved>
                <li>
                    <label>
                        <input type="checkbox" name="${scope}" value="true"
                               <#if approved == "true">checked</#if>>
                        ${scope}
                    </label>
                </li>
            </#list>
        </ul>
        <button type="submit" name="user_oauth_approval" value="true">Approve</button>
        <button type="submit" name="user_oauth_approval" value="false">Deny</button>
    </form>
</main>
</body>
</html>