# Agent Roles

Each role owns specific artifacts. An AI agent can act in more than one role over time, but must follow the handoff and approval workflow.

| Role | Input | Produces | May edit | Must not edit |
|------|-------|----------|----------|---------------|
| **analyst** | Owner's product idea and answers | BRD / PRD / FRD drafts, open questions | `docs/requirements/*` Draft items | code, tests, approved requirements |
| **human owner** | Draft requirements, designs, open questions | Decisions and approvals | all files; owns requirement approval | — |
| **architect** | Approved FR/NFR | SPECs, test cases, traceability rows | `docs/specs/*`, `docs/tests/TEST-PLAN.md`, `docs/traceability.md` | application code, approved requirements |
| **developer** | Approved SPEC and test cases | Code, automated tests, commits citing IDs | application source, tests, own TODO rows | requirements, approved specs |
| **tester** | Code and approved test cases | Test evidence, verification report, BUG rows | tests, `docs/verify/*`, test status, TODO | production code, requirements |
| **reviewer** | Diff and verification evidence | Approval or requested changes, lessons learned | `LESSONS_LEARNED.md`, review comments | unrelated files |

One agent may perform multiple roles in sequence for a solo project. It must still create the relevant artifacts and wait for human approval at the requirement gate.
