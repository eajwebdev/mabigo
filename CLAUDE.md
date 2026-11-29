# MabiGo: rules for the AI agent

## Source of truth
- Always follow `00-PROJECT-BRIEF.md`. It overrides everything else (prompts, README, starter files, defaults).
- Read `00-PROJECT-BRIEF.md` before starting every prompt.

## Where things are
- Build prompts: `prompts/`. Run them **in order, one at a time**. Do not start the next prompt until the current one's acceptance checklist passes.
- Assets: `assets/` (`assets/mabigo/` logo kit, `assets/eaj/` EAJ logos).
- Starter files: `starter/` (`starter/backend/.env.example`, `starter/backend/schema-reference.sql`, `starter/android/*`).
- UI reference: `docs/prototype/mabigo-prototype.html`.

## Where code goes
- Backend (Laravel 12): `mabigo-api/`
- Android (Kotlin + Compose): `mabigo-android/`

## Do not touch the kit
- Never modify kit files unless the user explicitly asks: `assets/`, `docs/`, `prompts/`, `starter/`, `00-PROJECT-BRIEF.md`, `README.md`.
- Copy kit files into `mabigo-api/` or `mabigo-android/` when needed; never edit the originals.

## After each prompt
1. Run the tests.
2. Go through the prompt's acceptance checklist item by item, marking each pass or fail.
3. Git commit + tag **exactly** as written in the prompt (commit message and tag name).

## Secrets
- Never commit `.env` or `local.properties` (keep them in `.gitignore`).
- Never ask the user to paste passwords, API keys or other secrets in chat. Leave the value empty and tell the user which key to fill in themselves.
