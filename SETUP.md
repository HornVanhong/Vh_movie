# Setup Guide — Movie Website

This repository is a requirements-and-agent-workflow starter. The frontend and backend application folders are created during the approved implementation phase.

## 1. Open the project

Extract the ZIP and open the `movie-website-project` folder in your AI coding tool.

## 2. Prerequisites to prepare

Install and verify these tools before application implementation:

- Git
- Java 21 JDK
- Node.js LTS and npm
- Docker Desktop or Docker Engine with Docker Compose
- PostgreSQL client (optional; Docker can provide the database)
- An IDE/editor such as IntelliJ IDEA or VS Code

Exact minimum versions for Node.js, PostgreSQL, and build tools should be recorded after the agent selects and verifies them.

## 3. Enable repository guards

From the project root:

```bash
git config core.hooksPath .githooks
python -m unittest discover -s .claude/hooks -p "test_*.py"
```

Run the traceability checker:

```bash
python .claude/hooks/trace_check.py
```

The hooks are safety checks, not a replacement for code review. Review `.claude/hooks/config.json` before changing guard modes.

## 4. Configure AI coding tools

- Claude Code: read `CLAUDE.md`; its instructions import `AGENTS.md`.
- Codex CLI and compatible agents: read `AGENTS.md`.
- Other agents: configure them to read `AGENTS.md` before acting.

Use `AI_IMPLEMENTATION_PROMPT.md` as the initial project prompt.

## 5. Approve requirements before coding

Review:
- `docs/requirements/BRD.md`
- `docs/requirements/PRD.md`
- `docs/requirements/FRD.md`

They are intentionally Draft. Confirm the scope and open questions, then update statuses only after the human owner approves.

## 6. Secrets and external API

Create local environment files only when the application setup defines the exact variables. Keep local `.env` files untracked. Copy placeholder names into `.env.example`; never put real credentials there.

Obtain a TMDB API credential only after reviewing the current TMDB API terms, attribution rules, and permitted usage. The credential belongs on the backend.

## 7. Application commands

The frontend/backend commands are not listed yet because those applications do not exist in this starter. The AI agent must add verified commands to `AGENTS.md` and the README when it creates them.
