## What
Closes #<issue>. One or two sentences on the change.

## How to test
`mvn verify` · new tests: `TC-...`

## AI provenance (required, feeds the Implementation chapter)
| File / method | AI-generated? | Tool | What a human changed and why |
|---|---|---|---|
| `src/main/java/...` | yes / partly / no | e.g. Claude, Copilot | e.g. "AI used double for money; replaced with Money (ADR-003)" |

## Checklist
- [ ] Follows CONTEXT.md (glossary, BR rules, no System.out outside cli)
- [ ] Tests added with `TC-` ids; `mvn verify` green
- [ ] Reviewed by someone other than the author
