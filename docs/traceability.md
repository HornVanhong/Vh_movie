# Traceability Matrix

> One row per FR/NFR. `.claude/hooks/trace_check.py` parses this table, so keep the header and column order.
> Multiple IDs in a cell are comma-separated. Use `-` for "none yet".
> Rows with Status `Draft` or `Withdrawn` are not required to have SPEC/TC.

| Requirement | PRD | BR | SPEC | TC | Status |
|-------------|-----|----|------|----|--------|
| FR-001 | PRD-001 | BR-001 | SPEC-002 | TC-009, TC-010, TC-011 | Verified |
| FR-002 | PRD-002 | BR-001 | SPEC-002 | TC-012, TC-013 | Verified |
| FR-003 | PRD-003 | BR-001 | SPEC-002 | TC-016, TC-017, TC-018 | Verified |
| FR-004 | PRD-004 | BR-002 | SPEC-003 | TC-021, TC-022, TC-023, TC-033 | Verified |
| FR-005 | PRD-004 | BR-002 | SPEC-003, SPEC-006 | TC-024, TC-025, TC-026, TC-033, TC-078 | Verified |
| FR-006 | PRD-004 | BR-002 | SPEC-003 | TC-029, TC-033 | Verified |
| FR-007 | PRD-005 | BR-002 | SPEC-004 | TC-034, TC-035, TC-036, TC-039 | Verified |
| FR-008 | PRD-005 | BR-002 | SPEC-004 | TC-036, TC-037, TC-039 | Verified |
| FR-009 | PRD-005 | BR-002 | SPEC-004 | TC-036, TC-038, TC-039 | Verified |
| FR-010 | PRD-006 | BR-002 | SPEC-005, SPEC-006 | TC-041, TC-042, TC-046, TC-085 | Verified |
| FR-011 | PRD-006 | BR-002 | SPEC-005, SPEC-006 | TC-043, TC-044, TC-045, TC-046, TC-086, TC-098 | Verified |
| FR-012 | PRD-002 | BR-001 | SPEC-002 | TC-014, TC-015 | Verified |
| FR-013 | PRD-006 | BR-001, BR-002 | SPEC-005, SPEC-006 | TC-040, TC-046, TC-084 | Verified |
| FR-014 | PRD-004 | BR-002, BR-004 | SPEC-003, SPEC-006 | TC-027, TC-028, TC-078 | Verified |
| FR-015 | PRD-004 | BR-002 | SPEC-003 | TC-031, TC-033 | Verified |
| NFR-001 | PRD-004 | BR-004 | SPEC-001, SPEC-003, SPEC-006 | TC-001, TC-004, TC-005, TC-008, TC-021, TC-024, TC-028, TC-030, TC-032, TC-069 | Verified |
| NFR-002 | PRD-004, PRD-005, PRD-006 | BR-002, BR-004 | SPEC-003, SPEC-004, SPEC-005, SPEC-006 | TC-031, TC-036, TC-037, TC-038, TC-045, TC-067, TC-078, TC-079 | Verified |
| NFR-003 | PRD-001, PRD-002, PRD-003 | BR-001 | SPEC-001, SPEC-002 | TC-001, TC-003, TC-018, TC-019, TC-020 | Verified |
| NFR-004 | PRD-001, PRD-002, PRD-003, PRD-004, PRD-005, PRD-006 | BR-001 | SPEC-001, SPEC-002, SPEC-003, SPEC-004, SPEC-005 | TC-006, TC-007, TC-011, TC-013, TC-047, TC-048, TC-049, TC-050, TC-051, TC-052, TC-053 | Verified |
| NFR-005 | PRD-001, PRD-002, PRD-003, PRD-004, PRD-005, PRD-006 | BR-003, BR-004 | SPEC-001, SPEC-002, SPEC-003, SPEC-004, SPEC-005, SPEC-006 | TC-002, TC-009, TC-021, TC-034, TC-041, TC-091 | Verified |
| FR-016 | PRD-007, PRD-008, PRD-009, PRD-010 | BR-005, BR-004 | SPEC-006 | TC-066, TC-067, TC-068, TC-069, TC-079, TC-092, TC-102 | Verified |
| FR-017 | PRD-007 | BR-005 | SPEC-006 | TC-070, TC-071 | Verified |
| FR-018 | PRD-007 | BR-005 | SPEC-006 | TC-072, TC-093, TC-100 | Verified |
| FR-019 | PRD-008 | BR-005 | SPEC-006 | TC-073, TC-074, TC-094, TC-100 | Verified |
| FR-020 | PRD-008 | BR-005, BR-004 | SPEC-006 | TC-075, TC-076, TC-077, TC-094, TC-100 | Verified |
| FR-021 | PRD-008, PRD-007 | BR-005, BR-004 | SPEC-006 | TC-078, TC-079, TC-080 | Verified |
| FR-022 | PRD-009 | BR-005 | SPEC-006 | TC-081, TC-096, TC-100 | Verified |
| FR-023 | PRD-009 | BR-005 | SPEC-006 | TC-082, TC-091, TC-096, TC-100 | Verified |
| FR-024 | PRD-009 | BR-005 | SPEC-006 | TC-083, TC-096 | Verified |
| FR-025 | PRD-009, PRD-006 | BR-005, BR-002 | SPEC-006 | TC-084 | Verified |
| FR-026 | PRD-009, PRD-006 | BR-005, BR-002 | SPEC-006 | TC-085, TC-098 | Verified |
| FR-027 | PRD-010 | BR-005, BR-004 | SPEC-006 | TC-070, TC-075, TC-076, TC-082, TC-083, TC-087, TC-088, TC-091 | Verified |
| FR-028 | PRD-010 | BR-005 | SPEC-006 | TC-089, TC-090, TC-097, TC-100 | Verified |
| FR-029 | PRD-011 | BR-001 | SPEC-006 | TC-099, TC-101 | Verified |
| NFR-006 | PRD-007, PRD-008, PRD-009, PRD-010, PRD-011 | BR-005, BR-001 | SPEC-006 | TC-092, TC-093, TC-094, TC-095, TC-096, TC-097, TC-101, TC-102, TC-103 | Verified |
| FR-030 | PRD-012 | BR-006 | - | - | Draft |
| FR-031 | PRD-012 | BR-006 | - | - | Draft |
| FR-032 | PRD-012 | BR-006 | - | - | Draft |
| FR-033 | PRD-012 | BR-006 | - | - | Draft |
| FR-034 | PRD-012 | BR-006 | - | - | Draft |
| FR-035 | PRD-013 | BR-006 | - | - | Draft |
| FR-036 | PRD-013 | BR-006 | - | - | Draft |
| FR-037 | PRD-014 | BR-006 | - | - | Draft |
| FR-038 | PRD-014 | BR-006 | - | - | Draft |
| FR-039 | PRD-014 | BR-006 | - | - | Draft |
| FR-040 | PRD-015, PRD-005 | BR-006, BR-002 | - | - | Draft |
| FR-041 | PRD-015, PRD-006 | BR-006, BR-002 | - | - | Draft |
| FR-042 | PRD-013, PRD-015 | BR-006 | - | - | Draft |
| FR-043 | PRD-014, PRD-012 | BR-006 | - | - | Draft |
| NFR-007 | PRD-012, PRD-014 | BR-006, BR-004 | - | - | Draft |
