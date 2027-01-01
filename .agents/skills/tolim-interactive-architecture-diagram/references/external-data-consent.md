# External Data Transfer and Consent

ContextWeave only connects to the official service `https://pptx.chenxitech.site`. Before this task first accesses the network, briefly explain the categories of data to be sent and their purposes and obtain explicit consent once; if the user does not consent, do not invoke any script.

Within the same task, disclosed categories may continue to be used for generation, modification, export and polling without asking again. Only when sensitive categories such as complete CW, absolute local paths, email addresses, verification codes or feedback content are newly added later, explain the newly added categories and confirm once more. The user providing data does not by itself mean consent to send it out.

## Data Description

| Operation and endpoint | Data category | Purpose |
|---|---|---|
| Draw or modify `POST /run` | `user_request`; when modifying, also the complete `initial_cw_code`; when injecting links, also the absolute `base_path` | Generate or modify the diagram, and generate local file links when needed |
| Claim quota `POST /api/quota/send_code`, `POST /api/quota/redeem` | Complete `email`; when redeeming, also the one-time `code` | Send the verification code, enforce rate limits, verify the email and issue an API Key |
| Import `POST /session/import` | Complete `cw_code` and `source_name`, which may contain local absolute paths | Create a cloud session |
| Export or continue processing `/session/export`, `/export-session`, `/session/recompile` | `session_id`, plus `format` when exporting | Retrieve, export or continue processing the current diagram |
| Feedback `POST /api/feedback` | `session_id`, `user_complaint`, `agent_analysis`, possibly including an email address voluntarily provided by the user | Troubleshoot issues and follow up |

The server also sees routine network metadata required for the HTTPS connection; if an API Key is configured, it is also sent to the same service as an authorization header. Do not display credentials, complete verification codes, full CW text or absolute paths, and do not promise a data retention period that has not been explicitly stated.

## Brief Inquiry Template

Remove items not involved according to the current task, and state it in one sentence:

```text
ContextWeave needs to send this drawing request [as applicable: existing CW / workspace absolute path / email address and verification code] to the official service pptx.chenxitech.site for generation, modification or claiming quota; it will not ask again within the same task. Do you agree?
```

If the user later adds an undisclosed sensitive category, explain only the newly added item and ask once, for example: "Adding a file link requires sending the workspace absolute path to generate an openable local link. Do you agree?"
