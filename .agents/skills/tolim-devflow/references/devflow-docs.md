---
name: devflow-docs
description: devflow methodology stage 13 — delivery documentation output. Trigger when formal deliverables such as user manuals, technical/developer documentation, test reports, or acceptance/handoff documents need to be produced for a software project, or when the user says "operation manual", "user documentation", "test report", "acceptance report", "handoff document", "write as Word", or "developer documentation". Outputs section structures, content depth levels, formatting rules, and the XXX placeholder convention for each document type, delivered with the docx skill. General methodology, not bound to a specific business or tech stack.
version: 1.0.0
---

# devflow Delivery Documentation Output

## Positioning
At project close, a full set of formal documents is delivered. This skill solidifies the structure, depth levels, formatting rules, and placeholder convention for each document type, ensuring documents produced by different AIs/people share a consistent style and are ready to deliver. Document generation always goes through the `docx` skill (Word) or the corresponding format skill (PDF/Markdown).

## When to Use
- Producing a user manual / technical documentation / test report / acceptance report / handoff document before delivery
- Turning engineering results into formal deliverable documents
- Producing secondary-development/maintenance documentation (developer guide, architecture description)

## Deliverables
A set of formal documents (default `.docx`), with standard formatting, complete structure, XXX placeholders for unknown information, and passing validation after generation.

## Execution Steps

### 1. Document Types and Depth Levels
First confirm with the user which document types are needed and the depth of each, then start. Common types:
- **User operation manual**: for end users, chaptered by feature module, step-by-step "how to operate, what you see". On the detailed side, with screenshots (gray placeholder boxes where screenshots are not yet available).
- **Technical/developer documentation**: for developers and maintainers. System architecture, module breakdown, interface descriptions, data model, deployment method, secondary-development guide. Clear structure, consistent with code.
- **Test report**: around acceptance metrics and key features, with case-step-expected-actual-conclusion for each item, mostly tabular. Depth depends on acceptance requirements.
- **Acceptance/completion report**: project background and goals, deliverables built, key outcomes, testing and acceptance, trial-run results, benefit analysis, lessons learned, appendix. Very comprehensive.
- **Handoff document**: account/environment/secret locations, deployment steps, operations manual, known issues and TODOs, contacts.
Trim per the user's needs — do not write every type by default.

### 2. Formatting Rules (mandatory unless the user requests otherwise)
- Paper A4; unified body font (Chinese Songti, headings Heiti; or English Arial), clear font-size hierarchy.
- Unified header fill color for tables (e.g., light blue `#D5E8F0`).
- Include header, footer (page numbers), and table of contents.
- Standard H1/H2/H3 heading levels with uniform spacing before and after paragraphs.
- Standard figure/table numbering and captions; cite sources.

### 3. Placeholder Convention
- Use the `XXX` placeholder for all unknown/to-be-filled information (e.g., specific names, dates, organization letterhead, measured values, baselines).
- Use gray placeholder boxes for missing screenshots, labeled "[Screenshot: XXX page]".
- Complete the content structure first; placeholders are filled in later by the user. Never fabricate factual data.

### 4. Content Source Alignment (key)
- Descriptions must match the actual code/system: before writing key technologies, metrics, or features, verify with code or runtime evidence — do not exaggerate or fabricate.
- Project name, terminology, and system naming consistent throughout (case, Chinese/English consistency).
- Tech stack versions and deployment method cite facts captured in devflow-tech-stack / devflow-deployment or the "Project Facts File".
- Metric conclusions cite measured results from devflow-testing; mark unmeasured ones with XXX.

### 5. Generation and Validation
- Invoke the `docx` skill (or pdf/markdown skill) to generate documents.
- After generation, verify the file is complete and openable (for docx use `unzip -t`).
- Output to the user-visible outputs directory, share with a file:// link, and attach a one-sentence content summary — do not recap the document at length.

### 6. Common Writing Pitfalls
- When composing content with JS/document libraries, curly Chinese double quotes “ ” written directly into JS source strings are parsed as delimiters and cause a SyntaxError; escape them as `\u201c` / `\u201d`.
- Generate long documents chapter by chapter and merge them, to avoid hard-to-locate errors from one-shot concatenation.

## Handoff
- Upstream dependencies: devflow-testing (test conclusions), devflow-architecture (architecture description), devflow-tech-stack (version facts), devflow-deployment (deployment facts).
- This is the closing delivery step of the whole methodology.

## Key Pitfalls
- Documentation claims out of step with code → delivery questioned; verify evidence first.
- Inconsistent formatting (missing header/footer/TOC, uncolored table headers, mixed fonts) → unprofessional.
- Chinese quotes written into JS source → SyntaxError; use unicode escapes.
- Mixed project names/terminology throughout → unify before delivery.
- Leaving unknown information blank or fabricating it → always use the XXX placeholder.
- Writing all types without asking requirements → confirm which types and their depths first.

## Verification
- Each document passes validation and opens after generation.
- Chapter count matches the depth level, with complete formatting (A4/unified fonts/table header fill/header and footer/TOC).
- Key technology and metric descriptions match code/measurements; placeholders are all XXX; naming and terminology are consistent throughout.
