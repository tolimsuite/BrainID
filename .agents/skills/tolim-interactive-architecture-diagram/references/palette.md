# Structured Color Scheme Handoff

The Skill first understands the user's semantic color scheme, then submits executable parameters; the backend uses deterministic color mixing and contrast rules. Do not leave color decisions only in the request body, and do not hardcode a color scheme based on some industry name.

## Three Choices When Creating a New Ordinary Diagram

- With an overall color scheme, semantic tones or a multi-color theme: the Agent chooses reasonable RGB within what the user expressed/authorized and submits it through `--base_palette`. Descriptions can stay in the body to explain intent; executable color values go in the parameters.
- Without an overall color preference: explicitly pass `--use_default_palette`; when only local highlights are needed, `--accent_targets` can also be passed.
- Editing an existing diagram: keep using the selected color scheme of the `session_id` or input CW and omit the palette; the default switch must not be mixed with an existing diagram. To change the overall diagram color scheme, use a new session.

The client rejects new ordinary diagrams missing a choice, empty palettes, unknown fields, unsupported versions, and conflicts between default and selection. There is no need to ask the user separately for Hex; the Agent decides routine visual choices reasonably, clarifying only for real ambiguity.

## Compatibility with Single Primary Color and Presets

Existing `{"primary":"#RRGGBB"}`, `{"style_preset":"corporate_blue"}` and declared versioned presets continue to be supported. Versioned presets own role colors and are not mixed with primary. Matrix/other authoring templates continue to query their own preset capabilities.

## General Two-Color and Canvas Background: base_palette version 1

```json
{"version":1,"primary":"#30564A","secondary":"#B67B35","background":"#F5F2E8"}
```

- version must be the integer 1; primary is required, secondary and background are optional; do not mix with style_preset.
- primary determines the color family of structural regions; secondary determines card borders and connection colors, defaulting to primary when omitted; background determines the whole canvas, defaulting to white when omitted.
- Dark style is expressed by choosing a darker background; the program derives card fills and font contrast according to background luminance; do not pass undeclared tone/style/industry fields.
- Color values use 6-digit Hex; the script can normalize supported explicit color names. Shadows, font sizes and pixel coordinates are not part of this protocol.
- Locally highlighted objects are still expressed through accent_targets; secondary does not mean all objects must be highlighted.

Before execution, read `/capabilities.co_design.palette`: versions, fields and routes must cover the fields and entry points used; the script performs the same check again. Currently version 1 supports joint generation (ordinary general / OutlineIntent), and does not support authoring/dedicated swimlane entry points. Do not drop the secondary color or background to bypass the check, and do not switch business structure/entry points without authorization; presets already supported by that entry point may be used, and when capability is genuinely insufficient, say so explicitly.

## Pre-Submission Checklist

Map each of the user's color requirements to overall fields or highlighted objects: a multi-color theme must not retain only one of its colors, and dark mode must not select only a dark primary while omitting the background. Check that the actual parameters contain the choice; do not assume natural-language understanding has already been passed. Saving, continued editing and export should keep the same scheme; do not re-select colors when the user has not changed colors.
